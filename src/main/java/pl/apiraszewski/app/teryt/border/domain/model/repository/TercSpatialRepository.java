package pl.apiraszewski.app.teryt.border.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.border.domain.model.TercAdjacentUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercNearbyUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercSpatialLevel;
import pl.apiraszewski.app.teryt.border.domain.model.TercUnitSpatialInfo;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * PostGIS spatial query repository over {@code terc} and {@code border} returning lightweight projections
 * without loading raw WKB/GeoJSON geometries.
 */
@Repository
@RequiredArgsConstructor
public class TercSpatialRepository {

  private static final Locale PL_LOCALE = Locale.forLanguageTag("pl-PL");

  /**
   * Conservative meters-per-degree divisor for Poland (49°N–55°N, where 1° lon ≈ 63.8 km, 1° lat ≈ 111.3 km),
   * used to pre-filter candidates with the GiST bounding-box operator ({@code &&}) before exact geography {@code ST_DWithin}.
   */
  private static final double SAFE_METERS_PER_DEGREE_POLAND = 60_000.0;

  private static final String UNIT_DETAILS_SQL = """
      SELECT TRIM(t.code) AS terc_code,
             t.name,
             t.type,
             tv.name AS voivodeship,
             td.name AS district,
             CASE WHEN b.geom IS NOT NULL THEN ROUND(ST_Y(ST_Centroid(b.geom))::numeric, 6)::double precision END AS centroid_lat,
             CASE WHEN b.geom IS NOT NULL THEN ROUND(ST_X(ST_Centroid(b.geom))::numeric, 6)::double precision END AS centroid_lon,
             ROUND(COALESCE(ts.area_m2, ST_Area(b.geom::geography))::numeric / 1000000.0, 2)::double precision AS area_km2,
             ts.population
      FROM terc t
      LEFT JOIN LATERAL (
          SELECT v.name
          FROM terc v
          WHERE v.voivodeship = t.voivodeship
            AND v.district IS NULL
            AND v.community IS NULL
            AND v.year_from <= ?
            AND (v.year_to IS NULL OR v.year_to >= ?)
          LIMIT 1
      ) tv ON true
      LEFT JOIN LATERAL (
          SELECT d.name
          FROM terc d
          WHERE t.community IS NOT NULL
            AND t.district IS NOT NULL
            AND d.voivodeship = t.voivodeship
            AND d.district = t.district
            AND d.community IS NULL
            AND d.year_from <= ?
            AND (d.year_to IS NULL OR d.year_to >= ?)
          LIMIT 1
      ) td ON true
      LEFT JOIN LATERAL (
          SELECT br.geom
          FROM border br
          WHERE br.geom IS NOT NULL
            AND (
                br.terc_code = t.code
                OR (
                    t.type IN ('miasto na prawach powiatu', 'miasto stołeczne, na prawach powiatu')
                    AND br.terc_code = RPAD(TRIM(t.code) || '011', 7, ' ')
                )
            )
          ORDER BY (br.terc_code = t.code) DESC
          LIMIT 1
      ) b ON true
      LEFT JOIN LATERAL (
          SELECT s.area_m2, s.population
          FROM terc_statistics s
          WHERE s.terc_code = t.code
          ORDER BY s.year DESC
          LIMIT 1
      ) ts ON true
      WHERE t.code = ?
        AND t.year_from <= ?
        AND (t.year_to IS NULL OR t.year_to >= ?)
      LIMIT 1
      """;

  private static final String VOIVODESHIP_LEVEL_CTE = """
      SELECT t.code, t.name, t.type, t.voivodeship, t.district, b.geom
      FROM terc t
      JOIN border b ON b.terc_code = t.code AND b.geom IS NOT NULL
      WHERE t.district IS NULL
        AND t.community IS NULL
        AND t.year_from <= ?
        AND (t.year_to IS NULL OR t.year_to >= ?)
      """;

  private static final String DISTRICT_LEVEL_CTE = """
      SELECT DISTINCT ON (t.code)
             t.code, t.name, t.type, t.voivodeship, t.district, b.geom
      FROM terc t
      JOIN border b
        ON b.geom IS NOT NULL
       AND (
           b.terc_code = t.code
           OR (
               t.type IN ('miasto na prawach powiatu', 'miasto stołeczne, na prawach powiatu')
               AND b.terc_code = RPAD(TRIM(t.code) || '011', 7, ' ')
           )
       )
      WHERE t.district IS NOT NULL
        AND t.community IS NULL
        AND t.year_from <= ?
        AND (t.year_to IS NULL OR t.year_to >= ?)
      ORDER BY t.code, (b.terc_code = t.code) DESC
      """;

  private static final String COMMUNE_LEVEL_CTE = """
      SELECT t.code, t.name, t.type, t.voivodeship, t.district, b.geom
      FROM terc t
      JOIN border b ON b.terc_code = t.code AND b.geom IS NOT NULL
      WHERE t.community IS NOT NULL
        AND t.year_from <= ?
        AND (t.year_to IS NULL OR t.year_to >= ?)
      """;

  private static final Map<TercSpatialLevel, String> UNITS_IN_RADIUS_SQL = forEachLevel(levelCte -> """
      WITH level_borders AS (
      """ + levelCte + """
      ),
      source_unit AS (
          SELECT code, geom
          FROM level_borders
          WHERE code = ?
          LIMIT 1
      )
      SELECT TRIM(lb.code) AS terc_code,
             lb.name,
             lb.type,
             tv.name AS voivodeship,
             td.name AS district,
             ROUND((ST_Distance(lb.geom::geography, src.geom::geography) / 1000.0)::numeric, 2)::double precision AS distance_km
      FROM level_borders lb
      CROSS JOIN source_unit src
      LEFT JOIN LATERAL (
          SELECT v.name
          FROM terc v
          WHERE v.voivodeship = lb.voivodeship
            AND v.district IS NULL
            AND v.community IS NULL
            AND v.year_from <= ?
            AND (v.year_to IS NULL OR v.year_to >= ?)
          LIMIT 1
      ) tv ON true
      LEFT JOIN LATERAL (
          SELECT d.name
          FROM terc d
          WHERE lb.district IS NOT NULL
            AND LENGTH(TRIM(lb.code)) > 4
            AND d.voivodeship = lb.voivodeship
            AND d.district = lb.district
            AND d.community IS NULL
            AND d.year_from <= ?
            AND (d.year_to IS NULL OR d.year_to >= ?)
          LIMIT 1
      ) td ON true
      WHERE lb.code <> src.code
        AND lb.geom && ST_Expand(src.geom, ?)
        AND ST_DWithin(lb.geom::geography, src.geom::geography, ?)
      ORDER BY ST_Distance(lb.geom::geography, src.geom::geography) ASC, lb.code ASC
      LIMIT ?
      """);

  private static final Map<TercSpatialLevel, String> ADJACENT_UNITS_SQL = forEachLevel(levelCte -> """
      WITH level_borders AS (
      """ + levelCte + """
      ),
      source_unit AS (
          SELECT code, geom
          FROM level_borders
          WHERE code = ?
          LIMIT 1
      )
      SELECT TRIM(lb.code) AS terc_code,
             lb.name,
             lb.type,
             tv.name AS voivodeship,
             td.name AS district
      FROM level_borders lb
      CROSS JOIN source_unit src
      LEFT JOIN LATERAL (
          SELECT v.name
          FROM terc v
          WHERE v.voivodeship = lb.voivodeship
            AND v.district IS NULL
            AND v.community IS NULL
            AND v.year_from <= ?
            AND (v.year_to IS NULL OR v.year_to >= ?)
          LIMIT 1
      ) tv ON true
      LEFT JOIN LATERAL (
          SELECT d.name
          FROM terc d
          WHERE lb.district IS NOT NULL
            AND LENGTH(TRIM(lb.code)) > 4
            AND d.voivodeship = lb.voivodeship
            AND d.district = lb.district
            AND d.community IS NULL
            AND d.year_from <= ?
            AND (d.year_to IS NULL OR d.year_to >= ?)
          LIMIT 1
      ) td ON true
      WHERE lb.code <> src.code
        AND lb.geom && src.geom
        AND (ST_Touches(lb.geom, src.geom) OR ST_Intersects(lb.geom, src.geom))
      ORDER BY lb.code ASC
      LIMIT ?
      """);

  private final JdbcTemplate jdbcTemplate;

  @Transactional(readOnly = true)
  public Optional<TercUnitSpatialInfo> findUnitDetails(String paddedTercCode, int year) {
    List<TercUnitSpatialInfo> rows = jdbcTemplate.query(
        UNIT_DETAILS_SQL,
        (rs, rowNum) -> {
          String trimmedCode = rs.getString("terc_code");
          TercSpatialLevel level = TercSpatialLevel.fromTrimmedCode(trimmedCode);
          return new TercUnitSpatialInfo(
              trimmedCode,
              rs.getString("name"),
              rs.getString("type"),
              level,
              normalizeVoivodeship(rs.getString("voivodeship")),
              rs.getString("district"),
              getNullableDouble(rs, "centroid_lat"),
              getNullableDouble(rs, "centroid_lon"),
              getNullableDouble(rs, "area_km2"),
              rs.getObject("population", Integer.class)
          );
        },
        year, year,
        year, year,
        paddedTercCode, year, year
    );
    return rows.stream().findFirst();
  }

  /**
   * Finds same-level TERC units within {@code radiusMeters} of the source unit's border using PostGIS {@code ST_DWithin}.
   */
  @Transactional(readOnly = true)
  public List<TercNearbyUnitInfo> findUnitsInRadius(
      String paddedTercCode,
      TercSpatialLevel level,
      int year,
      double radiusMeters,
      int limit
  ) {
    double expandDegrees = radiusMeters / SAFE_METERS_PER_DEGREE_POLAND;
    return jdbcTemplate.query(
        UNITS_IN_RADIUS_SQL.get(level),
        (rs, rowNum) -> new TercNearbyUnitInfo(
            rs.getString("terc_code"),
            rs.getString("name"),
            rs.getString("type"),
            normalizeVoivodeship(rs.getString("voivodeship")),
            rs.getString("district"),
            rs.getDouble("distance_km")
        ),
        year, year,
        paddedTercCode,
        year, year,
        year, year,
        expandDegrees,
        radiusMeters,
        limit
    );
  }

  /**
   * Finds adjacent same-level TERC units sharing a boundary with the source unit using PostGIS
   * {@code ST_Touches} / {@code ST_Intersects}.
   */
  @Transactional(readOnly = true)
  public List<TercAdjacentUnitInfo> findAdjacentUnits(
      String paddedTercCode,
      TercSpatialLevel level,
      int year,
      int limit
  ) {
    return jdbcTemplate.query(
        ADJACENT_UNITS_SQL.get(level),
        (rs, rowNum) -> new TercAdjacentUnitInfo(
            rs.getString("terc_code"),
            rs.getString("name"),
            rs.getString("type"),
            normalizeVoivodeship(rs.getString("voivodeship")),
            rs.getString("district")
        ),
        year, year,
        paddedTercCode,
        year, year,
        year, year,
        limit
    );
  }

  /** Prepares one query per level, so that no SQL is put together while serving a request. */
  private static Map<TercSpatialLevel, String> forEachLevel(UnaryOperator<String> sql) {
    return Map.of(
        TercSpatialLevel.VOIVODESHIP, sql.apply(VOIVODESHIP_LEVEL_CTE),
        TercSpatialLevel.DISTRICT, sql.apply(DISTRICT_LEVEL_CTE),
        TercSpatialLevel.COMMUNE, sql.apply(COMMUNE_LEVEL_CTE));
  }

  private static String normalizeVoivodeship(String raw) {
    return raw != null ? raw.trim().toLowerCase(PL_LOCALE) : null;
  }

  private static Double getNullableDouble(ResultSet rs, String column) throws SQLException {
    double value = rs.getDouble(column);
    return rs.wasNull() ? null : value;
  }
}
