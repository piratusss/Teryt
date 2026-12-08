package pl.apiraszewski.app.teryt.border.domain.model;

/**
 * Administrative hierarchy level used for same-level PostGIS spatial queries over TERC borders.
 */
public enum TercSpatialLevel {
  VOIVODESHIP("województwo"),
  DISTRICT("powiat"),
  COMMUNE("gmina");

  private final String polishName;

  TercSpatialLevel(String polishName) {
    this.polishName = polishName;
  }

  public String getPolishName() {
    return polishName;
  }

  /**
   * Resolves the administrative level from a trimmed TERC code length (2 = voivodeship, 4 = district, 7 = commune).
   */
  public static TercSpatialLevel fromTrimmedCode(String trimmedTercCode) {
    if (trimmedTercCode == null) {
      throw new IllegalArgumentException("Kod TERC nie może być pusty");
    }
    int len = trimmedTercCode.trim().length();
    if (len == 2) {
      return VOIVODESHIP;
    }
    if (len == 4) {
      return DISTRICT;
    }
    if (len == 7) {
      return COMMUNE;
    }
    throw new IllegalArgumentException(
        "Nieobsługiwana długość kodu TERC: " + trimmedTercCode + " (oczekiwano 2, 4 lub 7 cyfr)"
    );
  }
}
