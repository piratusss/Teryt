package pl.apiraszewski.app.teryt.simc.domain.model;

/**
 * Current locality with its location and inflection, which are null when PRNG does not have the locality.
 */
public interface SimcLocality {

  String getSymbol();

  String getName();

  String getTercCode();

  Double getLatitude();

  Double getLongitude();

  /** Genitive as written in PRNG: a full word or an ending after a hyphen ("-mowa"). */
  String getGenitive();

  String getAdjective();
}
