package pl.apiraszewski.app.teryt.dataset.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Sizes and dates of the data sets.
 */
@Repository
@RequiredArgsConstructor
public class DatasetRepository {

  /** Imported addresses are counted from import reports, because counting millions of rows takes seconds. */
  private static final Map<Dataset, String> STATE_SQL = new EnumMap<>(Map.of(
      Dataset.TERC, register("terc"),
      Dataset.SIMC, register("simc"),
      Dataset.ULIC, register("ulic"),
      Dataset.BORDER, table("border", "NULL::int[]"),
      Dataset.BUILDINGS, "SELECT coalesce(sum(loaded), 0) AS records, NULL::int[] AS years, max(imported_at) AS loaded_at FROM building_import",
      Dataset.POST_CODE, "SELECT count(*) AS records, (SELECT array_agg(DISTINCT year::int ORDER BY year::int) FROM post_code) AS years, "
          + "NULL::timestamp AS loaded_at FROM post_code WHERE year = (SELECT max(year) FROM post_code)",
      Dataset.SIMC_GEOGRAPHY, table("simc_geography", "NULL::int[]"),
      Dataset.TERC_STATISTICS, table("terc_statistics", "array_agg(DISTINCT year::int ORDER BY year::int)"),
      Dataset.TERC_POPULATION, table("terc_population", "array_agg(DISTINCT year::int ORDER BY year::int)"),
      Dataset.NUTS, table("nuts", "NULL::int[]")
  ));

  private final JdbcTemplate jdbcTemplate;

  public record State(long records, List<Integer> years, LocalDateTime loadedAt) {
  }

  public record Version(LocalDate sourceDate, LocalDateTime updatedAt) {
  }

  public State findState(Dataset dataset) {
    return jdbcTemplate.queryForObject(STATE_SQL.get(dataset), (row, index) -> {
      var years = row.getArray("years");
      var loadedAt = row.getTimestamp("loaded_at");
      return new State(row.getLong("records"), years == null ? List.of() : List.of((Integer[]) years.getArray()),
          loadedAt == null ? null : loadedAt.toLocalDateTime());
    });
  }

  public Map<Dataset, Version> findVersions() {
    Map<Dataset, Version> versions = new EnumMap<>(Dataset.class);
    jdbcTemplate.query("SELECT dataset, source_date, updated_at FROM dataset_version", row -> {
      versions.put(Dataset.valueOf(row.getString("dataset")),
          new Version(row.getObject("source_date", LocalDate.class), row.getTimestamp("updated_at").toLocalDateTime()));
    });
    return versions;
  }

  /** Remembers the date of the source file that has just been loaded. */
  public void saveVersion(Dataset dataset, LocalDate sourceDate) {
    jdbcTemplate.update("""
        INSERT INTO dataset_version (dataset, source_date) VALUES (?, ?)
        ON CONFLICT (dataset) DO UPDATE SET source_date = excluded.source_date, updated_at = CURRENT_TIMESTAMP
        """, dataset.name(), sourceDate);
  }

  private static String register(String table) {
    return """
        SELECT (SELECT count(*) FROM %1$s WHERE year_to IS NULL) AS records,
               array_agg(year::int ORDER BY year) AS years, max(imported_at) AS loaded_at
        FROM %1$s_year""".formatted(table);
  }

  private static String table(String table, String years) {
    return "SELECT count(*) AS records, %s AS years, NULL::timestamp AS loaded_at FROM %s".formatted(years, table);
  }
}
