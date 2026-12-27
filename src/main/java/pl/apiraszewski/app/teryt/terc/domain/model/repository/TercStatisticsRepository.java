package pl.apiraszewski.app.teryt.terc.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.terc.domain.model.NutsUnits.Nuts;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory.YearPopulation;
import pl.apiraszewski.app.teryt.terc.domain.model.TercRanking;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingLevel;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingMetric;

import java.util.List;
import java.util.Map;

/**
 * Rankings, population by year and NUTS units. Column names come from enums, values are always bound.
 */
@Repository
@RequiredArgsConstructor
public class TercStatisticsRepository {

  private static final Map<RankingMetric, String> RANKING_DESCENDING_SQL = rankingSql("DESC");
  private static final Map<RankingMetric, String> RANKING_ASCENDING_SQL = rankingSql("ASC");

  private final JdbcTemplate jdbcTemplate;

  /**
   * @param within TERC code of the parent unit, empty for the whole country
   */
  public TercRanking rank(RankingLevel level, RankingMetric metric, boolean descending, String within, int limit) {
    int[] total = new int[1];
    Integer[] year = new Integer[1];
    List<TercRanking.Item> units = jdbcTemplate.query((descending ? RANKING_DESCENDING_SQL : RANKING_ASCENDING_SQL).get(metric), (row, index) -> {
      total[0] = row.getInt("total");
      year[0] = row.getInt("year");
      double areaKm2 = row.getLong("area_m2") / 1_000_000.0;
      int population = row.getInt("population");
      return new TercRanking.Item(row.getInt("position"), row.getString("code"), row.getString("name"), row.getString("type"),
          row.getString("district"), row.getString("voivodeship"), population, Math.round(areaKm2 * 100) / 100.0,
          Math.round(population / areaKm2 * 10) / 10.0);
    }, level.getCodeLength(), within + "%", limit);
    return new TercRanking(year[0], total[0], units);
  }

  /**
   * A whole commune (last digit 1, 2 or 3) keeps its number when its type changes, so all its types form one series.
   */
  public List<YearPopulation> findPopulation(String code) {
    boolean commune = code.matches("\\d{6}[123]");
    return jdbcTemplate.query("SELECT year, population FROM terc_population WHERE "
            + (commune ? "terc_code IN (CAST(? AS CHAR(7)), CAST(? AS CHAR(7)), CAST(? AS CHAR(7)))" : "terc_code = CAST(? AS CHAR(7))") + " ORDER BY year",
        (row, index) -> new YearPopulation(row.getInt("year"), row.getInt("population")),
        commune ? new Object[]{code.substring(0, 6) + "1", code.substring(0, 6) + "2", code.substring(0, 6) + "3"} : new Object[]{code});
  }

  /** @param code TERC code of a voivodeship, or of a unit inside a district */
  public List<Nuts> findNuts(String code, int level) {
    // NUTS codes are hierarchical: PL, PL9 (level 1), PL91 (level 2), PL911 (level 3)
    return jdbcTemplate.query("""
        SELECT DISTINCT n.code, n.name FROM terc_nuts t
        JOIN nuts n ON n.level = ? AND n.code = left(t.nuts3, 2 + ?)
        WHERE t.district_code LIKE ? ORDER BY n.code
        """, (row, index) -> new Nuts(row.getString("code"), row.getString("name")),
        level, level, code.substring(0, Math.min(4, code.length())) + "%");
  }

  private static Map<RankingMetric, String> rankingSql(String direction) {
    String sql = """
      SELECT TRIM(t.code) AS code, t.name, t.type, d.name AS district, lower(v.name) AS voivodeship, s.year, s.population, s.area_m2,
             row_number() OVER (ORDER BY %1$s %2$s, t.code) AS position, count(*) OVER () AS total
      FROM terc t
      JOIN terc_statistics s ON s.terc_code = t.code AND s.year = (SELECT max(year) FROM terc_statistics) AND s.population IS NOT NULL
      LEFT JOIN terc d ON length(TRIM(t.code)) = 7 AND d.voivodeship = t.voivodeship AND d.district = t.district
                          AND d.community IS NULL AND d.year_to IS NULL
      LEFT JOIN terc v ON v.voivodeship = t.voivodeship AND v.district IS NULL AND v.year_to IS NULL
      WHERE t.year_to IS NULL AND length(TRIM(t.code)) = ? AND (t.category IS NULL OR t.category IN ('1', '2', '3'))
        AND TRIM(t.code) LIKE ?
      ORDER BY position LIMIT ?
      """;
    return Map.of(
        RankingMetric.POPULATION, sql.formatted("s.population", direction),
        RankingMetric.AREA, sql.formatted("s.area_m2", direction),
        RankingMetric.DENSITY, sql.formatted("s.population::double precision / s.area_m2", direction));
  }
}
