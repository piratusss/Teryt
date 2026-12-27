package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.List;

/**
 * Population of a unit at the end of each year (Statistics Poland, GUS).
 *
 * @param change difference between the last and the first year
 */
public record PopulationHistory(String tercCode, List<YearPopulation> years, int change, Double changePercent) {

  public record YearPopulation(int year, int population) {
  }

  public static PopulationHistory of(String tercCode, List<YearPopulation> years) {
    int first = years.getFirst().population();
    int change = years.getLast().population() - first;
    return new PopulationHistory(tercCode, years, change, first == 0 ? null : Math.round(change * 1000.0 / first) / 10.0);
  }
}
