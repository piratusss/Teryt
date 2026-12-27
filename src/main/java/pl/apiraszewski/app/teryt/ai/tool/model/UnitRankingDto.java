package pl.apiraszewski.app.teryt.ai.tool.model;

import java.util.List;

/** Ranking of units calculated by the database, so that the model does not sort or count anything. */
public record UnitRankingDto(String metric, Integer year, int comparedUnits, List<Unit> units) {

  public record Unit(int position, String tercCode, String name, String type, String district, String voivodeship, Integer population,
      double areaKm2, Double populationPerKm2) {
  }
}
