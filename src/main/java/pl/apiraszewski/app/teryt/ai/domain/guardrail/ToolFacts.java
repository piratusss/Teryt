package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Codes and numbers that the tools returned in one request. Only these may appear in the answer.
 *
 * @param counts numbers of inhabitants and records, which may have 7 digits like a code
 */
public record ToolFacts(Set<String> tercCodes, Set<String> simcCodes, Set<String> ulicCodes, Set<String> postalCodes, Set<String> counts) {

  public static final ToolFacts NONE = new ToolFacts(Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

  private static final Pattern TERC = Pattern.compile("\"(?:tercCode|sourceTercCode)\"\\s*:\\s*\"(\\d{2,7})\"");
  private static final Pattern SIMC = Pattern.compile("\"simcCode\"\\s*:\\s*\"(\\d{7})\"");
  private static final Pattern ULIC = Pattern.compile("\"ulicCode\"\\s*:\\s*\"(\\d{5})\"");
  private static final Pattern POSTAL = Pattern.compile("\"(?:postalCode|givenPostalCode)\"\\s*:\\s*\"(\\d{2}-\\d{3})\"");
  private static final Pattern COUNT = Pattern.compile("\"(?:population|records)\"\\s*:\\s*(\\d+)");

  public ToolFacts {
    tercCodes = Set.copyOf(tercCodes);
    simcCodes = Set.copyOf(simcCodes);
    ulicCodes = Set.copyOf(ulicCodes);
    postalCodes = Set.copyOf(postalCodes);
    counts = Set.copyOf(counts);
  }

  /** Reads the fields of a tool result by their names. */
  public static ToolFacts of(String toolOutput) {
    if (toolOutput == null || toolOutput.isBlank()) {
      return NONE;
    }
    return new ToolFacts(find(TERC, toolOutput), find(SIMC, toolOutput), find(ULIC, toolOutput), find(POSTAL, toolOutput), find(COUNT, toolOutput));
  }

  Set<String> sevenDigitCodes() {
    return union(tercCodes, simcCodes);
  }

  public ToolFacts plus(ToolFacts other) {
    return new ToolFacts(union(tercCodes, other.tercCodes), union(simcCodes, other.simcCodes), union(ulicCodes, other.ulicCodes),
        union(postalCodes, other.postalCodes), union(counts, other.counts));
  }

  private static Set<String> find(Pattern pattern, String text) {
    Set<String> found = new LinkedHashSet<>();
    pattern.matcher(text).results().forEach(match -> found.add(match.group(1)));
    return found;
  }

  private static Set<String> union(Set<String> first, Set<String> second) {
    Set<String> all = new LinkedHashSet<>(first);
    all.addAll(second);
    return all;
  }
}
