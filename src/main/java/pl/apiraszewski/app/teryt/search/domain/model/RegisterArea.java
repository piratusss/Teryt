package pl.apiraszewski.app.teryt.search.domain.model;

import java.util.regex.Pattern;

/**
 * Where to search: in a TERC unit, in a SIMC locality, or in the whole country when both are {@code null}.
 */
public record RegisterArea(String tercCode, String simcCode) {

  public static final RegisterArea POLAND = new RegisterArea(null, null);
  private static final Pattern TERC = Pattern.compile("\\d{2}|\\d{4}|\\d{7}");
  private static final Pattern SIMC = Pattern.compile("\\d{7}");

  public RegisterArea {
    tercCode = checked(tercCode, TERC, "tercCode must have 2, 4 or 7 digits");
    simcCode = checked(simcCode, SIMC, "simcCode must have 7 digits");
  }

  public boolean isWholeCountry() {
    return tercCode == null && simcCode == null;
  }

  private static String checked(String code, Pattern pattern, String message) {
    if (code == null || code.isBlank()) {
      return null;
    }
    String trimmed = code.trim();
    if (!pattern.matcher(trimmed).matches()) {
      throw new IllegalArgumentException(message);
    }
    return trimmed;
  }
}
