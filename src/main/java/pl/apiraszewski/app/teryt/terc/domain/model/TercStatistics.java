package pl.apiraszewski.app.teryt.terc.domain.model;

/**
 * Official area and population of a territorial unit; delegations of cities have no population.
 */
public interface TercStatistics {

  String getTercCode();

  Integer getYear();

  Long getAreaM2();

  Integer getPopulation();
}
