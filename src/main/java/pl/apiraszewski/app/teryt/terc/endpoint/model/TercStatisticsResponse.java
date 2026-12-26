package pl.apiraszewski.app.teryt.terc.endpoint.model;

import pl.apiraszewski.app.teryt.terc.domain.model.TercStatistics;

/**
 * Official area (GUGiK) and population (Statistics Poland, GUS) of a territorial unit.
 */
public record TercStatisticsResponse(String tercCode, int year, double areaKm2, Integer population, Double populationPerKm2) {

  private static final double M2_PER_KM2 = 1_000_000.0;

  public static TercStatisticsResponse of(TercStatistics statistics) {
    double areaKm2 = statistics.getAreaM2() / M2_PER_KM2;
    Integer population = statistics.getPopulation();
    return new TercStatisticsResponse(statistics.getTercCode(), statistics.getYear(), Math.round(areaKm2 * 100) / 100.0, population,
        population == null ? null : Math.round(population / areaKm2 * 10) / 10.0);
  }
}
