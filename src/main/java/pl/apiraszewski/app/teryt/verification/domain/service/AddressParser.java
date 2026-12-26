package pl.apiraszewski.app.teryt.verification.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.domain.service.PostCodeService;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;
import pl.apiraszewski.app.teryt.verification.domain.model.ParsedAddress;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Recognises address components in free text.
 *
 * <p>Every word sequence that names a locality is a candidate. Candidates are scored by whether the remaining words name
 * a street of that locality and whether the postal code belongs to it. Equally good candidates are reported as
 * ambiguous instead of picking one of them.
 */
@Component
@RequiredArgsConstructor
class AddressParser {

  private static final int MAX_TOKENS = 20;
  private static final int MAX_NAME_TOKENS = 6;

  private static final int STREET_SCORE = 100;
  private static final int POSTAL_CODE_LOCALITY_SCORE = 40;
  private static final int POSTAL_CODE_COMMUNE_SCORE = 20;
  private static final int NAME_TOKEN_SCORE = 15;
  private static final int NUMBER_AFTER_NAME_PENALTY = 10;
  private static final int STREET_POSITION_PENALTY = 30;
  private static final int LOCALITY_PART_PENALTY = 5;
  private static final int EXACT_SPELLING_SCORE = 1;

  /** SIMC kind of locality: a city. */
  private static final String CITY_KIND = "96";

  private static final Pattern POSTAL_CODE = Pattern.compile("\\b(\\d{2}-\\d{3})\\b");
  private static final Pattern SPACED_SLASH = Pattern.compile("(\\d[A-Za-z]?)\\s*/\\s*(\\d)");
  /** "12 A" is the building 12A, but "7 m 3" is a flat, "5 A. Mickiewicza" a patron and "5 w" a preposition. */
  private static final Pattern SPACED_LETTER = Pattern.compile(
      "(?<![\\p{L}\\d])((?:\\d+[A-Za-z]?[/-])?\\d+)[ \\t]+(?![mM][ \\t]*\\d)([A-Za-z&&[^iouwz]])(?![\\p{L}\\p{Nd}.])");
  private static final Pattern APARTMENT = Pattern.compile(
      "(?i)\\b(\\d+[a-z]?(?:/\\d+[a-z]?)?)\\s*(?:m|lok)\\b?\\.?\\s*(\\d+[a-z]?)\\b");
  private static final Pattern HOUSE_NUMBER = Pattern.compile("\\d+[A-Za-z]{0,2}(?:[/-]\\d+[A-Za-z]{0,2})?");

  /** Street type words mapped to their spelling in the ULIC register. */
  private static final Map<String, String> STREET_TYPES = Map.ofEntries(
      Map.entry("ul", "ul."), Map.entry("ulica", "ul."),
      Map.entry("al", "al."), Map.entry("aleja", "al."), Map.entry("aleje", "al."),
      Map.entry("pl", "pl."), Map.entry("plac", "pl."),
      Map.entry("os", "os."), Map.entry("osiedle", "os."),
      Map.entry("rondo", "rondo"), Map.entry("bulwar", "bulw."), Map.entry("skwer", "skwer")
  );
  private static final Set<String> NUMBER_WORDS = Set.of("nr", "numer");
  private static final Set<String> HIGHER_UNIT_WORDS = Set.of("gmina", "gm", "powiat", "pow", "wojewodztwo", "woj");

  private final SimcService simcService;
  private final UlicService ulicService;
  private final PostCodeService postCodeService;

  ParsedAddress parse(String rawAddress) {
    String text = rawAddress;
    ParsedAddress.ParsedAddressBuilder result = ParsedAddress.builder();

    Matcher postalMatcher = POSTAL_CODE.matcher(text);
    String postalCode = null;
    if (postalMatcher.find()) {
      postalCode = postalMatcher.group(1);
      text = text.substring(0, postalMatcher.start()) + " , " + text.substring(postalMatcher.end());
    }
    text = SPACED_LETTER.matcher(text).replaceAll("$1$2");
    text = SPACED_SLASH.matcher(text).replaceAll("$1/$2");
    Matcher apartmentMatcher = APARTMENT.matcher(text);
    if (apartmentMatcher.find()) {
      result.apartmentNumber(apartmentMatcher.group(2));
      text = text.substring(0, apartmentMatcher.end(1)) + " " + text.substring(apartmentMatcher.end());
    }

    List<Token> tokens = tokenize(text);
    result.postalCode(postalCode)
        .streetType(tokens.stream().map(Token::streetType).filter(Objects::nonNull).findFirst().orElse(null));

    List<Candidate> best = bestCandidates(tokens, postalCode);
    if (best.isEmpty()) {
      return result.houseNumber(textAt(tokens, findHouseNumber(tokens, null, null))).build();
    }

    Candidate first = best.getFirst();
    int houseNumber = findHouseNumber(tokens, first.span(), first.street());
    result.houseNumber(textAt(tokens, houseNumber));
    if (best.stream().map(c -> c.city().getSymbol()).distinct().count() > 1) {
      boolean sameName = best.stream().map(c -> normalize(c.city().getName())).distinct().count() == 1;
      boolean differOnlyByCity = sameName && best.stream().allMatch(c -> c.street() == null && c.postalScore() > 0)
          && !hasUnrecognisedWords(tokens, first, houseNumber);
      return result.ambiguous(true)
          .cityName(sameName ? first.city().getName() : null)
          .candidates(differOnlyByCity ? best.stream().map(Candidate::city).distinct().toList() : List.of())
          .build();
    }

    result.city(first.city()).cityName(first.city().getName());
    if (first.street() != null) {
      if (first.street().tied()) {
        result.ambiguous(true);
      } else {
        result.street(first.street().street()).streetType(first.street().street().getType());
        return result.build();
      }
    }
    return result.unrecognisedWords(hasUnrecognisedWords(tokens, first, houseNumber)).build();
  }

  /** True when words remain besides the locality, the house number, higher units and the post town. */
  private static boolean hasUnrecognisedWords(List<Token> tokens, Candidate candidate, int houseNumber) {
    boolean higherUnit = false;
    for (int i = 0; i < tokens.size(); i++) {
      Token token = tokens.get(i);
      if (i > 0 && tokens.get(i - 1).segment() != token.segment()) {
        higherUnit = false;
      }
      if (candidate.span().contains(i) || i == houseNumber) {
        higherUnit = false;
        continue;
      }
      if (HIGHER_UNIT_WORDS.contains(token.normalized())) {
        higherUnit = true;
      }
      boolean unitName = higherUnit && token.streetType() == null && !token.isHouseNumber();
      if (!unitName && !candidate.isInPostTown(tokens, i)) {
        return true;
      }
    }
    return false;
  }

  private static String textAt(List<Token> tokens, int index) {
    return index < 0 ? null : tokens.get(index).text();
  }

  private List<Candidate> bestCandidates(List<Token> tokens, String postalCode) {
    List<Span> spans = nameSpans(tokens);
    if (spans.isEmpty()) {
      return List.of();
    }
    Set<String> names = spans.stream().map(Span::name).collect(Collectors.toSet());
    Map<String, List<SimcEntity>> citiesByName = simcService.findByNormalizedNames(names, Optional.empty()).stream()
        .collect(Collectors.groupingBy(city -> normalize(city.getName())));
    if (citiesByName.isEmpty()) {
      return List.of();
    }
    Map<String, List<UlicDetails>> streetsByCity = findStreets(citiesByName.values().stream().flatMap(List::stream).toList(),
        streetNames(tokens, spans));
    Set<PostCodeDetails> postCodes = postCodeService.getByPostCode(postalCode, Optional.empty());

    List<Candidate> candidates = new ArrayList<>();
    for (Span span : spans) {
      if (isStreetOrHigherUnitName(tokens, span)) {
        continue;
      }
      for (SimcEntity city : citiesByName.getOrDefault(span.name(), List.of())) {
        StreetMatch street = matchStreet(tokens, span, streetsByCity.getOrDefault(city.getSymbol(), List.of()));
        int postalScore = postalCodeScore(city, postCodes);
        boolean streetPosition = followsStreetType(tokens, span);
        if (streetPosition && street == null && postalScore == 0) {
          continue;
        }
        int score = postalScore + NAME_TOKEN_SCORE * span.length()
            + (street != null ? street.score() : 0)
            + (span.isSpelledLike(tokens, city.getName()) ? EXACT_SPELLING_SCORE : 0)
            - (city.getSymbol().equals(city.getSymbolPod()) ? 0 : LOCALITY_PART_PENALTY)
            - (streetPosition ? STREET_POSITION_PENALTY : 0)
            - (isHouseNumberAt(tokens, span.end(), span.segment()) ? NUMBER_AFTER_NAME_PENALTY : 0);
        // "Tomisław 5, 59-720 Raciborowice": the post office may be in another locality or repeat the same name
        boolean ownPostalCode = postalScore == POSTAL_CODE_LOCALITY_SCORE && isHouseNumberAt(tokens, span.end(), span.segment());
        List<Span> postTowns = spans.stream()
            .filter(other -> other.name().equals(span.name())
                || (ownPostalCode && citiesByName.containsKey(other.name()) && other.isWholeSegment(tokens)))
            .toList();
        candidates.add(new Candidate(city, span, street, score, postalScore, postTowns));
      }
    }
    int bestScore = candidates.stream().mapToInt(Candidate::score).max().orElse(0);
    return candidates.stream().filter(c -> c.score() == bestScore).toList();
  }

  /** Streets by locality symbol, with streets of city districts assigned to the city. */
  private Map<String, List<UlicDetails>> findStreets(List<SimcEntity> cities, Set<String> names) {
    Map<String, String> cityByCode = cities.stream()
        .filter(city -> CITY_KIND.equals(city.getRm()))
        .collect(Collectors.toMap(AddressParser::districtCode, SimcEntity::getSymbol, (first, second) -> first));
    Map<String, String> cityBySymbol = new HashMap<>();
    if (!cityByCode.isEmpty()) {
      simcService.findCityDistricts(cityByCode.keySet(), Optional.empty())
          .forEach(district -> cityBySymbol.put(district.getSymbol(), cityByCode.get(districtCode(district))));
    }
    Set<String> symbols = cities.stream().map(SimcEntity::getSymbol).collect(Collectors.toSet());
    symbols.addAll(cityBySymbol.keySet());

    Map<String, List<UlicDetails>> streets = new HashMap<>();
    for (UlicDetails street : ulicService.findByNormalizedNames(symbols, names, Optional.empty())) {
      streets.computeIfAbsent(street.getSym(), key -> new ArrayList<>()).add(street);
      String city = cityBySymbol.get(street.getSym());
      if (city != null) {
        streets.computeIfAbsent(city, key -> new ArrayList<>()).add(street);
      }
    }
    return streets;
  }

  private static String districtCode(SimcEntity city) {
    return city.getVoivodeship() + city.getDistrict();
  }

  /** Names to look up in ULIC, which may hold the street type inside the name ("Aleje Jerozolimskie", "Plac Wolności"). */
  private static Set<String> streetNames(List<Token> tokens, List<Span> spans) {
    Set<String> names = spans.stream().map(Span::name).collect(Collectors.toSet());
    tokens.stream().filter(token -> token.streetType() != null).map(Token::normalized).forEach(names::add);
    for (Span span : spans) {
      Token previous = span.start() > 0 ? tokens.get(span.start() - 1) : null;
      if (previous != null && previous.segment() == span.segment() && previous.streetType() != null) {
        STREET_TYPES.forEach((word, type) -> {
          if (type.equals(previous.streetType())) {
            names.add(word + " " + span.name());
          }
        });
      }
    }
    return names;
  }

  private static int postalCodeScore(SimcEntity city, Set<PostCodeDetails> postCodes) {
    if (postCodes.stream().anyMatch(p -> p.getSimcCode() != null
        && (p.getSimcCode().equals(city.getSymbol()) || p.getSimcCode().equals(city.getSymbolPod())))) {
      return POSTAL_CODE_LOCALITY_SCORE;
    }
    return postCodes.stream().anyMatch(p -> city.getCode().equals(p.getTercCode())) ? POSTAL_CODE_COMMUNE_SCORE : 0;
  }

  /** Finds the street of one locality named by the words outside the locality name. */
  private static StreetMatch matchStreet(List<Token> tokens, Span city, List<UlicDetails> streets) {
    List<StreetMatch> matches = new ArrayList<>();
    for (UlicDetails street : streets) {
      List<String> name = words(street.getName_1());
      String typeInName = name.size() > 1 ? STREET_TYPES.get(name.getFirst()) : null;
      if (typeInName != null) {
        name = name.subList(1, name.size());
      }
      for (int start = 0; start + name.size() <= tokens.size(); start++) {
        StreetMatch match = matchStreetAt(tokens, city, street, typeInName, name, start);
        if (match != null) {
          matches.add(match);
        }
      }
    }
    int bestScore = matches.stream().mapToInt(StreetMatch::score).max().orElse(0);
    List<StreetMatch> best = matches.stream().filter(m -> m.score() == bestScore).toList();
    if (best.isEmpty()) {
      return null;
    }
    boolean tied = best.stream().map(m -> m.street().getSymUl()).distinct().count() > 1;
    return best.getFirst().withTied(tied);
  }

  private static StreetMatch matchStreetAt(List<Token> tokens, Span city, UlicDetails street, String typeInName,
                                           List<String> name, int start) {
    int segment = tokens.get(start).segment();
    int end = start + name.size();
    for (int i = start; i < end; i++) {
      Token token = tokens.get(i);
      if (token.segment() != segment || city.contains(i) || !token.normalized().equals(name.get(i - start))) {
        return null;
      }
    }
    boolean nameEnds = end == tokens.size() || tokens.get(end).segment() != segment || city.contains(end)
        || tokens.get(end).isHouseNumber();
    if (!nameEnds) {
      return null;
    }

    // Words before the main name must belong to the second part of the register name ("3" Maja, "Adama" Mickiewicza)
    int first = start;
    while (first > 0 && tokens.get(first - 1).segment() == segment && !city.contains(first - 1)
        && tokens.get(first - 1).streetType() == null) {
      first--;
    }
    List<String> leading = tokens.subList(first, start).stream().map(Token::normalized).toList();
    List<String> secondPart = words(street.getName_2());
    boolean leadingFits = leading.stream().allMatch(word -> secondPart.stream().anyMatch(part -> isSameOrShortened(word, part)));
    boolean numbersPresent = secondPart.stream().filter(AddressParser::hasDigit).allMatch(leading::contains);
    if (!leadingFits || !numbersPresent) {
      return null;
    }

    String typedType = first > 0 && !city.contains(first - 1) ? tokens.get(first - 1).streetType() : null;
    String expectedType = typedType != null ? typedType : "ul.";
    int score = STREET_SCORE + leading.size() + name.size() + (expectedType.equals(street.getType()) || expectedType.equals(typeInName) ? 1 : 0);
    return new StreetMatch(street, first, end, score, false);
  }

  private static boolean isSameOrShortened(String word, String registerWord) {
    return hasDigit(word) ? registerWord.equals(word) : registerWord.startsWith(word);
  }

  /** Index of the number right after the street, otherwise of the last number that is not a part of any name. */
  private static int findHouseNumber(List<Token> tokens, Span city, StreetMatch street) {
    if (street != null && isHouseNumberAt(tokens, street.end(), tokens.get(street.start()).segment())) {
      return street.end();
    }
    for (int i = tokens.size() - 1; i >= 0; i--) {
      boolean used = (city != null && city.contains(i)) || (street != null && i >= street.start() && i < street.end());
      boolean startsStreetName = i > 0 && tokens.get(i - 1).streetType() != null;
      if (tokens.get(i).isHouseNumber() && !used && !startsStreetName) {
        return i;
      }
    }
    return -1;
  }

  private static boolean isStreetOrHigherUnitName(List<Token> tokens, Span span) {
    if (span.start() == 0 || tokens.get(span.start() - 1).segment() != span.segment()) {
      return false;
    }
    Token previous = tokens.get(span.start() - 1);
    return previous.streetType() != null || HIGHER_UNIT_WORDS.contains(previous.normalized());
  }

  /** True when a street type precedes the span and no house number separates them ("ul. Stara [Leśna]"). */
  private static boolean followsStreetType(List<Token> tokens, Span span) {
    for (int i = span.start() - 1; i >= 0 && tokens.get(i).segment() == span.segment(); i--) {
      if (tokens.get(i).streetType() != null) {
        return true;
      }
      boolean startsStreetName = i > 0 && tokens.get(i - 1).streetType() != null;
      if (tokens.get(i).isHouseNumber() && !startsStreetName) {
        return false;
      }
    }
    return false;
  }

  private static boolean isHouseNumberAt(List<Token> tokens, int index, int segment) {
    return index < tokens.size() && tokens.get(index).segment() == segment && tokens.get(index).isHouseNumber();
  }

  private static List<Span> nameSpans(List<Token> tokens) {
    List<Span> spans = new ArrayList<>();
    for (int start = 0; start < tokens.size(); start++) {
      int segment = tokens.get(start).segment();
      StringBuilder name = new StringBuilder();
      for (int end = start; end < Math.min(tokens.size(), start + MAX_NAME_TOKENS); end++) {
        Token token = tokens.get(end);
        if (token.segment() != segment || token.streetType() != null) {
          break;
        }
        name.append(end == start ? "" : " ").append(token.normalized());
        if (name.length() > 1 && !token.isHouseNumber()) {
          spans.add(new Span(start, end + 1, segment, name.toString()));
        }
      }
    }
    return spans;
  }

  private static List<Token> tokenize(String text) {
    List<Token> tokens = new ArrayList<>();
    String[] segments = text.split("[,;\\r\\n]");
    for (int segment = 0; segment < segments.length; segment++) {
      for (String word : segments[segment].replaceAll("[\"'’„”]", "").replaceAll("[^\\p{L}\\p{Nd}/-]", " ").trim().split("\\s+")) {
        String normalized = normalize(word);
        if (!normalized.isEmpty() && !NUMBER_WORDS.contains(normalized) && tokens.size() < MAX_TOKENS) {
          tokens.add(new Token(word, normalized, segment, STREET_TYPES.get(normalized)));
        }
      }
    }
    return tokens;
  }

  private static List<String> words(String name) {
    return name == null || name.isBlank() ? List.of() : Arrays.asList(normalize(name).split("\\s+"));
  }

  /** Must match the normalization in {@code UlicRepository.findBySymsAndNormalizedNames} for Polish names. */
  static String normalize(String value) {
    return Normalizer.normalize(value.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .replace('ł', 'l')
        .replaceAll("[.\"']", "");
  }

  private static boolean hasDigit(String value) {
    return value.chars().anyMatch(Character::isDigit);
  }

  private record Token(String text, String normalized, int segment, String streetType) {
    boolean isHouseNumber() {
      return HOUSE_NUMBER.matcher(text).matches();
    }
  }

  /** Words {@code start} (inclusive) to {@code end} (exclusive) of one comma-separated segment. */
  private record Span(int start, int end, int segment, String name) {
    boolean contains(int index) {
      return index >= start && index < end;
    }

    boolean isWholeSegment(List<Token> tokens) {
      return (start == 0 || tokens.get(start - 1).segment() != segment)
          && (end == tokens.size() || tokens.get(end).segment() != segment);
    }

    int length() {
      return end - start;
    }

    /** Compares with diacritics, which {@link #name} does not have. */
    boolean isSpelledLike(List<Token> tokens, String registerName) {
      return tokens.subList(start, end).stream().map(Token::text).collect(Collectors.joining(" ")).equalsIgnoreCase(registerName);
    }
  }

  private record StreetMatch(UlicDetails street, int start, int end, int score, boolean tied) {
    StreetMatch withTied(boolean value) {
      return new StreetMatch(street, start, end, score, value);
    }
  }

  private record Candidate(SimcEntity city, Span span, StreetMatch street, int score, int postalScore,
                           List<Span> postTowns) {
    boolean isInPostTown(List<Token> tokens, int index) {
      return tokens.get(index).streetType() == null && postTowns.stream().anyMatch(town -> town.contains(index));
    }
  }
}
