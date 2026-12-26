package pl.apiraszewski.app.teryt.verification.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Common form of house numbers, so that "12a", "12A" and "12 a" mean the same building.
 */
public final class HouseNumber {

  private static final Pattern WHITESPACE = Pattern.compile("\\s+");

  private HouseNumber() {
  }

  public static String normalize(String raw) {
    return raw == null ? null : WHITESPACE.matcher(raw).replaceAll("").toUpperCase(Locale.ROOT);
  }
}
