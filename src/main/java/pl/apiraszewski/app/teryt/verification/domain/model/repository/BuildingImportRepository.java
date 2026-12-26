package pl.apiraszewski.app.teryt.verification.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyIn;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.infrastructure.exception.BuildingImportException;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport.Rejection;
import pl.apiraszewski.app.teryt.verification.domain.model.HouseNumber;
import pl.apiraszewski.app.teryt.verification.domain.model.PrgAddress;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Bulk SQL of the PRG address import. Every method except the queries must run in one transaction per voivodeship:
 * the staging table lives only until its end.
 */
@Repository
@RequiredArgsConstructor
public class BuildingImportRepository {

  private static final int MAX_REPORTED_REJECTIONS = 1000;
  private static final int COPY_BUFFER_SIZE = 1 << 16;

  private final JdbcTemplate jdbcTemplate;

  /** Source of addresses that hands each one over to the given consumer. */
  @FunctionalInterface
  public interface AddressSource {
    void forEach(Consumer<PrgAddress> consumer);
  }

  /** Streams addresses into the staging table and returns their number. */
  public int stage(AddressSource source) {
    jdbcTemplate.execute("""
        CREATE TEMP TABLE IF NOT EXISTS prg_stage
        (
            prg_id UUID, simc TEXT, place TEXT, ulic TEXT, street TEXT, house_no TEXT, house_no_norm TEXT,
            post_code TEXT, northing DOUBLE PRECISION, easting DOUBLE PRECISION, version_date DATE, reason TEXT
        ) ON COMMIT DROP
        """);
    jdbcTemplate.execute("TRUNCATE prg_stage");
    Integer count = jdbcTemplate.execute((ConnectionCallback<Integer>) connection -> {
      CopyIn copy = connection.unwrap(PGConnection.class).getCopyAPI().copyIn("""
          COPY prg_stage (prg_id, simc, place, ulic, street, house_no, house_no_norm, post_code, northing, easting, version_date)
          FROM STDIN WITH (ENCODING 'UTF8')
          """);
      try {
        CopyBuffer buffer = new CopyBuffer(copy);
        source.forEach(buffer::add);
        buffer.flush();
        copy.endCopy();
        return buffer.count;
      } finally {
        if (copy.isActive()) {
          copy.cancelCopy();
        }
      }
    });
    jdbcTemplate.update("""
        UPDATE prg_stage p
        SET reason = CASE
            WHEN p.simc IS NULL THEN 'NO_SIMC'
            WHEN NOT EXISTS (SELECT 1 FROM simc s WHERE s.symbol = p.simc AND s.year_to IS NULL) THEN 'UNKNOWN_SIMC'
            WHEN coalesce(p.house_no_norm, '') = '' OR length(p.house_no) > 20 THEN 'BAD_HOUSE_NUMBER'
            ELSE 'NO_LOCATION' END
        WHERE p.simc IS NULL
           OR NOT EXISTS (SELECT 1 FROM simc s WHERE s.symbol = p.simc AND s.year_to IS NULL)
           OR coalesce(p.house_no_norm, '') = '' OR length(p.house_no) > 20
           OR p.northing IS NULL OR p.easting IS NULL
        """);
    jdbcTemplate.execute("ANALYZE prg_stage");
    return count == null ? 0 : count;
  }

  public void deleteVoivodeship(String voivodeship) {
    jdbcTemplate.update("DELETE FROM buildings WHERE voivodeship = ?", voivodeship);
    jdbcTemplate.update("DELETE FROM building_import WHERE voivodeship = ?", voivodeship);
  }

  /** Copies valid staged addresses to "buildings" with codes taken from the current SIMC and ULIC registers. */
  public int loadStaged() {
    return jdbcTemplate.update("""
        INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location, ulic, street,
                               house_no, house_no_norm, post_code, geom, version_date)
        SELECT p.prg_id, s.code, s.voivodeship, s.district, s.community, s.symbol, left(p.place, 56), u.sym_ul,
               left(p.street, 205), p.house_no, p.house_no_norm,
               CASE WHEN p.post_code ~ '^\\d{2}-\\d{3}$' AND p.post_code <> '00-000' THEN p.post_code END,
               ST_Transform(ST_SetSRID(ST_MakePoint(p.easting, p.northing), 2180), 4326), p.version_date
        FROM prg_stage p
        JOIN simc s ON s.symbol = p.simc AND s.year_to IS NULL
        LEFT JOIN (SELECT DISTINCT sym_ul FROM ulic WHERE year_to IS NULL AND sym_ul ~ '^\\d{5}$') u ON u.sym_ul = p.ulic
        WHERE p.reason IS NULL
        """);
  }

  /** Counts loaded addresses on streets, and those of them whose street has no code in the ULIC register. */
  public StreetCount countStreets(String voivodeship) {
    return jdbcTemplate.queryForObject("""
        SELECT count(*) AS on_street, count(*) FILTER (WHERE ulic IS NULL) AS unknown
        FROM buildings WHERE voivodeship = ? AND street IS NOT NULL
        """, (row, index) -> new StreetCount(row.getInt("on_street"), row.getInt("unknown")), voivodeship);
  }

  public record StreetCount(int onStreet, int unknown) {
  }

  public void saveReport(String voivodeship, String sourceFile, int loaded, int rejected, int unknownStreet) {
    jdbcTemplate.update("""
        INSERT INTO building_import (voivodeship, source_file, imported_at, loaded, rejected, unknown_street)
        VALUES (?, ?, localtimestamp, ?, ?, ?)
        """, voivodeship, sourceFile, loaded, rejected, unknownStreet);
    jdbcTemplate.update("""
        INSERT INTO building_import_rejection (voivodeship, prg_id, reason, simc, place, street, house_no)
        SELECT ?, prg_id, reason, left(simc, 20), left(place, 100), left(street, 205), left(house_no, 50)
        FROM prg_stage WHERE reason IS NOT NULL
        """, voivodeship);
  }

  public boolean isImported(String voivodeship) {
    return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM building_import WHERE voivodeship = ?)", Boolean.class, voivodeship));
  }

  public List<BuildingImportReport> findReports() {
    return jdbcTemplate.query("SELECT * FROM building_import ORDER BY voivodeship", (row, index) -> {
      String voivodeship = row.getString("voivodeship");
      return new BuildingImportReport(voivodeship, row.getString("source_file"), row.getTimestamp("imported_at").toLocalDateTime(),
          row.getInt("loaded"), row.getInt("rejected"), row.getInt("unknown_street"), findRejections(voivodeship));
    });
  }

  private List<Rejection> findRejections(String voivodeship) {
    return jdbcTemplate.query("SELECT * FROM building_import_rejection WHERE voivodeship = ? ORDER BY id LIMIT ?",
        (row, index) -> new Rejection(row.getObject("prg_id", UUID.class), row.getString("reason"), row.getString("simc"),
            row.getString("place"), row.getString("street"), row.getString("house_no")),
        voivodeship, MAX_REPORTED_REJECTIONS);
  }

  /** Rows in the COPY text format, sent to the database in chunks. */
  private static final class CopyBuffer {

    private final CopyIn copy;
    private final StringBuilder rows = new StringBuilder(COPY_BUFFER_SIZE + 1024);
    private int count;

    private CopyBuffer(CopyIn copy) {
      this.copy = copy;
    }

    private void add(PrgAddress address) {
      field(address.prgId()).append('\t');
      field(address.simc()).append('\t');
      field(address.placeName()).append('\t');
      field(address.ulic()).append('\t');
      field(address.streetName()).append('\t');
      field(address.houseNumber()).append('\t');
      field(HouseNumber.normalize(address.houseNumber())).append('\t');
      field(address.postCode()).append('\t');
      field(address.northing()).append('\t');
      field(address.easting()).append('\t');
      field(address.versionDate()).append('\n');
      count++;
      if (rows.length() >= COPY_BUFFER_SIZE) {
        try {
          flush();
        } catch (SQLException e) {
          throw new BuildingImportException("Could not send PRG addresses to the database", e);
        }
      }
    }

    private StringBuilder field(Object value) {
      if (value == null) {
        return rows.append("\\N");
      }
      String text = value.toString();
      for (int i = 0; i < text.length(); i++) {
        char c = text.charAt(i);
        switch (c) {
          case '\\' -> rows.append("\\\\");
          case '\t' -> rows.append("\\t");
          case '\n' -> rows.append("\\n");
          case '\r' -> rows.append("\\r");
          default -> rows.append(c);
        }
      }
      return rows;
    }

    private void flush() throws SQLException {
      byte[] bytes = rows.toString().getBytes(StandardCharsets.UTF_8);
      copy.writeToCopy(bytes, 0, bytes.length);
      rows.setLength(0);
    }
  }
}
