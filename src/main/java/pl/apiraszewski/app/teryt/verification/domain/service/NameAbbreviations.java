package pl.apiraszewski.app.teryt.verification.domain.service;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Abbreviations used in names of streets and localities. The registers mix both spellings ("gen. Andersa", "Generała
 * Maczka") and people do too, so words are compared by their full forms. All words are normalized: lower case, without
 * diacritics and dots.
 */
final class NameAbbreviations {

  /** Titles that a street name may have or skip: "gen. Andersa" and "Andersa" are the same street. */
  private static final Map<String, Set<String>> TITLES = Map.ofEntries(
      Map.entry("abp", Set.of("arcybiskupa")),
      Map.entry("abpa", Set.of("arcybiskupa")),
      Map.entry("bp", Set.of("biskupa")),
      Map.entry("bpa", Set.of("biskupa")),
      Map.entry("dr", Set.of("doktora")),
      Map.entry("gen", Set.of("generala")),
      Map.entry("hetm", Set.of("hetmana")),
      Map.entry("hm", Set.of("harcmistrza")),
      Map.entry("hr", Set.of("hrabiego")),
      Map.entry("inz", Set.of("inzyniera")),
      Map.entry("kard", Set.of("kardynala")),
      Map.entry("kpr", Set.of("kaprala")),
      Map.entry("kpt", Set.of("kapitana")),
      Map.entry("ks", Set.of("ksiedza", "ksiecia")),
      Map.entry("marsz", Set.of("marszalka")),
      Map.entry("mjr", Set.of("majora")),
      Map.entry("plk", Set.of("pulkownika")),
      Map.entry("por", Set.of("porucznika")),
      Map.entry("ppor", Set.of("podporucznika")),
      Map.entry("pplk", Set.of("podpulkownika")),
      Map.entry("prof", Set.of("profesora")),
      Map.entry("prym", Set.of("prymasa")),
      Map.entry("rtm", Set.of("rotmistrza")),
      Map.entry("sierz", Set.of("sierzanta"))
  );

  /** Words that belong to the name: "Świętego Jana" and "Jana" are different streets. */
  private static final Map<String, Set<String>> NAME_PARTS = Map.ofEntries(
      Map.entry("bl", Set.of("blogoslawionego", "blogoslawionej")),
      Map.entry("sw", Set.of("swietego", "swietej", "swietych", "swieta", "swiety")),
      Map.entry("k", Set.of("kolo")),
      Map.entry("kuj", Set.of("kujawski", "kujawska", "kujawskie")),
      Map.entry("maz", Set.of("mazowiecki", "mazowiecka", "mazowieckie")),
      Map.entry("podl", Set.of("podlaski", "podlaska", "podlaskie")),
      Map.entry("pom", Set.of("pomorski", "pomorska", "pomorskie")),
      Map.entry("sl", Set.of("slaski", "slaska", "slaskie")),
      Map.entry("wlkp", Set.of("wielkopolski", "wielkopolska", "wielkopolskie"))
  );

  private NameAbbreviations() {
  }

  static boolean isTitle(String word) {
    return TITLES.containsKey(word) || TITLES.values().stream().anyMatch(forms -> forms.contains(word));
  }

  static boolean isAbbreviation(String word) {
    return TITLES.containsKey(word) || NAME_PARTS.containsKey(word);
  }

  /** True for the same word and for an abbreviation with any of its full forms, but not for "świętego" and "świętej". */
  static boolean isSameWord(String first, String second) {
    if (first.equals(second)) {
      return true;
    }
    Set<String> common = new HashSet<>(fullForms(first));
    common.retainAll(fullForms(second));
    return !common.isEmpty();
  }

  /** All spellings under which the registers may hold the word, starting with the word itself. */
  static Set<String> spellings(String word) {
    Set<String> spellings = new LinkedHashSet<>();
    spellings.add(word);
    for (Map<String, Set<String>> abbreviations : Set.of(TITLES, NAME_PARTS)) {
      abbreviations.forEach((abbreviation, forms) -> {
        if (abbreviation.equals(word)) {
          spellings.addAll(forms);
        } else if (forms.contains(word)) {
          spellings.add(abbreviation);
        }
      });
    }
    return spellings;
  }

  private static Set<String> fullForms(String word) {
    Set<String> title = TITLES.get(word);
    return title != null ? title : NAME_PARTS.getOrDefault(word, Set.of(word));
  }
}
