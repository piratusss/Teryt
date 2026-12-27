package pl.apiraszewski.app.teryt.terc.domain.model;

import java.util.List;

/**
 * European statistical units of a TERC unit. A voivodeship has several NUTS 3 units, and mazowieckie also two NUTS 2 units.
 */
public record NutsUnits(String tercCode, List<Nuts> nuts1, List<Nuts> nuts2, List<Nuts> nuts3) {

  public record Nuts(String code, String name) {
  }
}
