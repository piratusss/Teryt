package pl.apiraszewski.app.teryt.verification.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressPoint;
import pl.apiraszewski.app.teryt.verification.domain.model.GeoPoint;
import pl.apiraszewski.app.teryt.verification.domain.model.ReverseGeocodingResult.Commune;

import java.util.List;
import java.util.Optional;

/**
 * Coordinates of addresses, streets and localities, and addresses around a point.
 */
@Repository
@RequiredArgsConstructor
public class AddressLocationRepository {

  /** Shortest degrees in Poland (55°N for longitude), so that the box always covers the whole radius. */
  private static final double MIN_METERS_PER_DEGREE_LON = 63_000.0;
  private static final double MIN_METERS_PER_DEGREE_LAT = 111_000.0;

  private final JdbcTemplate jdbcTemplate;

  public List<AddressPoint> findNearest(double lat, double lon, double radiusM, int limit) {
    return jdbcTemplate.query("""
        WITH point AS (SELECT ST_SetSRID(ST_MakePoint(?, ?), 4326) AS geom)
        SELECT b.teryt, b.simc, b.location, b.ulic, b.street, b.house_no, b.post_code,
               ST_Y(b.geom) AS lat, ST_X(b.geom) AS lon, ST_Distance(b.geom::geography, p.geom::geography) AS distance
        FROM point p
        JOIN buildings b ON b.geom && ST_Expand(p.geom, ?, ?)
        WHERE ST_DWithin(b.geom::geography, p.geom::geography, ?)
        ORDER BY distance, b.id
        LIMIT ?
        """, (row, index) -> new AddressPoint(row.getString("teryt"), row.getString("simc"), row.getString("location"),
            row.getString("ulic"), row.getString("street"), row.getString("house_no"), row.getString("post_code"),
            row.getDouble("lat"), row.getDouble("lon"), Math.round(row.getDouble("distance") * 10) / 10.0),
        lon, lat, radiusM / MIN_METERS_PER_DEGREE_LON, radiusM / MIN_METERS_PER_DEGREE_LAT, radiusM, limit);
  }

  /** Finds the commune by its border; the name comes from the newest TERC data. */
  public Optional<Commune> findCommune(double lat, double lon) {
    return jdbcTemplate.query("""
        SELECT TRIM(t.code) AS code, t.name, t.type, d.name AS district, lower(v.name) AS voivodeship
        FROM border b
        JOIN terc t ON t.code = b.terc_code AND t.year_to IS NULL AND t.community IS NOT NULL
        LEFT JOIN terc d ON d.voivodeship = t.voivodeship AND d.district = t.district AND d.community IS NULL AND d.year_to IS NULL
        LEFT JOIN terc v ON v.voivodeship = t.voivodeship AND v.district IS NULL AND v.year_to IS NULL
        WHERE ST_Intersects(b.geom, ST_SetSRID(ST_MakePoint(?, ?), 4326))
        ORDER BY t.code LIMIT 1
        """, (row, index) -> new Commune(row.getString("code"), row.getString("name"), row.getString("type"),
        row.getString("district"), row.getString("voivodeship")), lon, lat).stream().findFirst();
  }

  /**
   * @param ulic        street code, {@code null} for an address without a street
   * @param houseNumber in the form of {@code HouseNumber.normalize}
   */
  public Optional<GeoPoint> findBuilding(String simc, String ulic, String houseNumber) {
    return findPoint("SELECT ST_Y(geom) AS lat, ST_X(geom) AS lon FROM buildings WHERE " + buildingCondition(ulic) + " ORDER BY id LIMIT 1",
        buildingArguments(simc, ulic, houseNumber));
  }

  /**
   * Postal codes of a building; a few buildings have more than one, and some have none.
   *
   * @param ulic        street code, {@code null} for an address without a street
   * @param houseNumber in the form of {@code HouseNumber.normalize}
   */
  public List<String> findPostalCodes(String simc, String ulic, String houseNumber) {
    return jdbcTemplate.queryForList("SELECT DISTINCT post_code FROM buildings WHERE " + buildingCondition(ulic)
        + " AND post_code IS NOT NULL ORDER BY post_code", String.class, buildingArguments(simc, ulic, houseNumber));
  }

  private static String buildingCondition(String ulic) {
    return "simc = ? AND " + (ulic == null ? "ulic IS NULL AND street IS NULL" : "ulic = ?") + " AND house_no_norm = ?";
  }

  private static Object[] buildingArguments(String simc, String ulic, String houseNumber) {
    return ulic == null ? new Object[]{simc, houseNumber} : new Object[]{simc, ulic, houseNumber};
  }

  /** The address closest to the middle of the street, so that the point always lies on it. */
  public Optional<GeoPoint> findStreet(String simc, String ulic) {
    return findPoint("""
        WITH street AS (SELECT id, geom FROM buildings WHERE simc = ? AND ulic = ?),
             middle AS (SELECT ST_Centroid(ST_Collect(geom)) AS geom FROM street)
        SELECT ST_Y(s.geom) AS lat, ST_X(s.geom) AS lon FROM street s, middle m
        ORDER BY ST_Distance(s.geom, m.geom), s.id LIMIT 1
        """, simc, ulic);
  }

  public Optional<GeoPoint> findLocality(String simc) {
    return findPoint("SELECT latitude AS lat, longitude AS lon FROM simc_geography WHERE symbol = ?", simc);
  }

  private Optional<GeoPoint> findPoint(String sql, Object... args) {
    return jdbcTemplate.query(sql, (row, index) -> new GeoPoint(row.getDouble("lat"), row.getDouble("lon")), args).stream().findFirst();
  }
}
