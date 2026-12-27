package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.List;

/**
 * First units of a ranking.
 *
 * @param year  year of the area and population
 * @param total number of all units that were compared
 */
public record TercRanking(Integer year, int total, List<Item> units) {

  public record Item(int position, String tercCode, String name, String type, String district, String voivodeship,
      Integer population, double areaKm2, Double populationPerKm2) {
  }
}
