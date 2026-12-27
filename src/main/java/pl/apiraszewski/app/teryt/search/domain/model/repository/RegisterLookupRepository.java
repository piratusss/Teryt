package pl.apiraszewski.app.teryt.search.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.search.domain.model.FoundRecords;
import pl.apiraszewski.app.teryt.search.domain.model.LocalityMatch;
import pl.apiraszewski.app.teryt.search.domain.model.PostalCodeLocality;
import pl.apiraszewski.app.teryt.search.domain.model.RegisterArea;
import pl.apiraszewski.app.teryt.search.domain.model.StreetMatch;
import pl.apiraszewski.app.teryt.simc.domain.enums.SimcLevel;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Searches the current SIMC and ULIC records and the newest postal codes, together with the names of their units.
 * All SQL fragments are constants of this class; values are always bound.
 */
@Repository
@RequiredArgsConstructor
public class RegisterLookupRepository {

  /** Joins names of the units of a table with alias r; district and commune may be missing in TERC. */
  private static final String UNIT_JOINS = """
       LEFT JOIN terc c ON c.code = r.code AND c.year_to IS NULL
       LEFT JOIN terc d ON d.voivodeship = r.voivodeship AND d.district = r.district AND d.community IS NULL AND d.year_to IS NULL
       LEFT JOIN terc v ON v.voivodeship = r.voivodeship AND v.district IS NULL AND v.year_to IS NULL
      """;

  /**
   * Streets and districts of the five largest cities are registered under codes of the districts (last digit 8 and 9),
   * so a search in the city has to include them.
   */
  private static final String IN_TERC_UNIT = """
       AND (CAST(:terc AS text) IS NULL OR r.code LIKE :terc || '%'
            OR (length(:terc) = 7 AND right(:terc, 1) = '1' AND left(r.code, 4) = left(:terc, 4) AND r.category IN ('8', '9')))
      """;

  /** The locality itself and, for a city, its districts. */
  private static final String LOCALITY_WITH_DISTRICTS = """
      SELECT :simc UNION ALL
      SELECT part.symbol FROM simc city
      JOIN simc part ON part.voivodeship = city.voivodeship AND part.district = city.district AND part.rm IN ('95', '98') AND part.year_to IS NULL
      WHERE city.symbol = :simc AND city.rm = '96' AND city.year_to IS NULL
      """;

  private static final String LOCALITY_COLUMNS = """
      SELECT r.symbol, r.name, r.rm, CASE WHEN r.symbol <> r.symbol_pod THEN main.name END AS main_name, TRIM(r.code) AS terc_code,
             c.name AS commune, d.name AS district, lower(v.name) AS voivodeship, g.latitude, g.longitude, count(*) OVER () AS total
      FROM simc r
       LEFT JOIN simc main ON main.symbol = r.symbol_pod AND main.year_to IS NULL
       LEFT JOIN simc_geography g ON g.symbol = r.symbol
      """ + UNIT_JOINS;

  private static final String STREETS_WHERE = """
      SELECT r.sym_ul, TRIM(concat_ws(' ', NULLIF(r.type, ''), NULLIF(r.name_2, ''), r.name_1)) AS street, r.sym, s.name AS city,
             TRIM(r.code) AS terc_code, c.name AS commune, d.name AS district, lower(v.name) AS voivodeship, count(*) OVER () AS total
      FROM ulic r
       LEFT JOIN simc s ON s.symbol = r.sym AND s.year_to IS NULL
      """ + UNIT_JOINS + """
      WHERE r.year_to IS NULL AND immutable_unaccent(lower(r.name_1)) LIKE immutable_unaccent(:lastWord)
        AND (translate(immutable_unaccent(lower(concat_ws(' ', NULLIF(r.name_2, ''), r.name_1))), '."''', '') LIKE immutable_unaccent(:pattern)
             OR translate(immutable_unaccent(lower(r.name_1)), '."''', '') LIKE immutable_unaccent(:pattern))
      """ + IN_TERC_UNIT;
  private static final String STREETS_ORDER = " ORDER BY r.name_1, r.name_2, r.code, r.sym, r.sym_ul LIMIT :limit";
  private static final String STREETS_SQL = STREETS_WHERE + STREETS_ORDER;
  private static final String STREETS_IN_LOCALITY_SQL = STREETS_WHERE + " AND r.sym IN (" + LOCALITY_WITH_DISTRICTS + ")" + STREETS_ORDER;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  /**
   * @param pattern pattern of LIKE for the name in lower case; a name without wildcards matches exactly
   */
  public FoundRecords<LocalityMatch> findLocalities(String pattern, RegisterArea area, int limit) {
    return find(LOCALITY_COLUMNS + """
        WHERE r.year_to IS NULL AND immutable_unaccent(lower(r.name)) LIKE immutable_unaccent(:pattern)
        """ + IN_TERC_UNIT + """
        ORDER BY (r.rm = '96') DESC, (r.symbol = r.symbol_pod) DESC, r.code, r.name, r.symbol LIMIT :limit
        """, parameters(area).addValue("pattern", pattern).addValue("limit", limit), RegisterLookupRepository::toLocality);
  }

  /** Newest names of communes by their TERC codes, also of those that no longer exist. */
  public Map<String, String> findCommuneNames(Collection<String> tercCodes) {
    return findNames("SELECT DISTINCT ON (code) TRIM(code) AS code, name FROM terc WHERE code IN (:codes) ORDER BY code, year_from DESC", tercCodes);
  }

  /** Newest names of localities by their SIMC codes, also of those that no longer exist. */
  public Map<String, String> findLocalityNames(Collection<String> simcCodes) {
    return findNames("SELECT DISTINCT ON (symbol) symbol AS code, name FROM simc WHERE symbol IN (:codes) ORDER BY symbol, year_from DESC", simcCodes);
  }

  private Map<String, String> findNames(String sql, Collection<String> codes) {
    Map<String, String> names = new HashMap<>();
    if (!codes.isEmpty()) {
      jdbcTemplate.query(sql, new MapSqlParameterSource("codes", codes), row -> {
        names.put(row.getString("code"), row.getString("name"));
      });
    }
    return names;
  }

  public List<LocalityMatch> findLocality(String simcCode) {
    return find(LOCALITY_COLUMNS + " WHERE r.year_to IS NULL AND r.symbol = :simc",
        parameters(new RegisterArea(null, simcCode)), RegisterLookupRepository::toLocality).items();
  }

  /**
   * @param pattern  pattern of LIKE for the full name or its main part, in lower case and without punctuation
   * @param lastWord pattern of LIKE for the last word of the name, which lets the database use the trigram index
   */
  public FoundRecords<StreetMatch> findStreets(String pattern, String lastWord, RegisterArea area, int limit) {
    return find(area.simcCode() == null ? STREETS_SQL : STREETS_IN_LOCALITY_SQL,
        parameters(area).addValue("pattern", pattern).addValue("lastWord", lastWord).addValue("limit", limit),
        (row, index) -> new StreetMatch(row.getString("sym_ul"), row.getString("street"), row.getString("sym"), row.getString("city"),
            row.getString("terc_code"), row.getString("commune"), row.getString("district"), row.getString("voivodeship")));
  }

  /** Localities with the given code in the newest year that has it. */
  public FoundRecords<PostalCodeLocality> findPostalCodeLocalities(String postalCode, int limit) {
    return find("""
        WITH entries AS (
            SELECT simc_code, min(terc_code) AS terc_code, count(DISTINCT ulic_code) AS streets, max(year) AS year
            FROM post_code
            WHERE post_code = :postalCode AND year = (SELECT max(year) FROM post_code WHERE post_code = :postalCode)
            GROUP BY simc_code)
        SELECT e.*, s.name AS city, c.name AS commune, lower(v.name) AS voivodeship, count(*) OVER () AS total
        FROM entries e
        LEFT JOIN simc s ON s.symbol = e.simc_code AND s.year_to IS NULL
        LEFT JOIN terc c ON c.code = CAST(e.terc_code AS CHAR(7)) AND c.year_to IS NULL
        LEFT JOIN terc v ON v.voivodeship = left(e.terc_code, 2) AND v.district IS NULL AND v.year_to IS NULL
        ORDER BY (s.rm = '96') DESC NULLS LAST, s.name, e.simc_code LIMIT :limit
        """, new MapSqlParameterSource("postalCode", postalCode).addValue("limit", limit),
        (row, index) -> new PostalCodeLocality(row.getString("simc_code"), row.getString("city"), row.getString("terc_code"),
            row.getString("commune"), row.getString("voivodeship"), row.getInt("streets"), row.getInt("year")));
  }

  /** Names of streets of one locality with the given code, in the newest year that has the code. */
  public List<String> findPostalCodeStreets(String postalCode, String simcCode, int limit) {
    return jdbcTemplate.queryForList("""
        SELECT DISTINCT street.name FROM post_code p
        CROSS JOIN LATERAL (
            SELECT TRIM(concat_ws(' ', NULLIF(u.type, ''), NULLIF(u.name_2, ''), u.name_1)) AS name
            FROM ulic u WHERE u.sym_ul = p.ulic_code AND u.year_to IS NULL LIMIT 1) street
        WHERE p.post_code = :postalCode AND p.simc_code = :simc AND p.year = (SELECT max(year) FROM post_code WHERE post_code = :postalCode)
        ORDER BY street.name LIMIT :limit
        """, new MapSqlParameterSource("postalCode", postalCode).addValue("simc", simcCode).addValue("limit", limit), String.class);
  }

  /**
   * Codes of a locality or of one of its streets, from the newest year that has the locality.
   *
   * @param ulicCode {@code null} for the whole locality
   */
  public FoundRecords<String> findPostalCodes(String simcCode, String ulicCode, int limit) {
    return find("""
        WITH place AS MATERIALIZED (
            SELECT post_code, ulic_code, year FROM post_code WHERE simc_code IN (""" + LOCALITY_WITH_DISTRICTS + """
        ))
        SELECT post_code, count(*) OVER () AS total FROM place
        WHERE year = (SELECT max(year) FROM place) AND (CAST(:ulic AS text) IS NULL OR ulic_code = :ulic)
        GROUP BY post_code ORDER BY post_code LIMIT :limit
        """, new MapSqlParameterSource("simc", simcCode).addValue("ulic", ulicCode).addValue("limit", limit),
        (row, index) -> row.getString("post_code"));
  }

  private <T> FoundRecords<T> find(String sql, MapSqlParameterSource parameters, RowMapper<T> mapper) {
    long[] total = {0};
    List<T> items = jdbcTemplate.query(sql, parameters, (row, index) -> {
      total[0] = row.getLong("total");
      return mapper.mapRow(row, index);
    });
    return new FoundRecords<>(total[0], items);
  }

  private static MapSqlParameterSource parameters(RegisterArea area) {
    return new MapSqlParameterSource("terc", area.tercCode()).addValue("simc", area.simcCode());
  }

  private static LocalityMatch toLocality(ResultSet row, int index) throws SQLException {
    return new LocalityMatch(row.getString("symbol"), row.getString("name"),
        SimcLevel.parseByCode(Integer.parseInt(row.getString("rm"))).map(SimcLevel::getName).orElse(null),
        row.getString("main_name"), row.getString("terc_code"), row.getString("commune"), row.getString("district"),
        row.getString("voivodeship"), row.getObject("latitude", Double.class), row.getObject("longitude", Double.class));
  }
}
