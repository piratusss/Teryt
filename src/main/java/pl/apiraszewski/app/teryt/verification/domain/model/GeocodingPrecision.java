package pl.apiraszewski.app.teryt.verification.domain.model;

/** What the returned coordinates point at. */
public enum GeocodingPrecision {
  BUILDING,
  /** An address in the middle of the street, because the building is unknown. */
  STREET,
  /** Main point of the locality. */
  LOCALITY,
  NONE
}
