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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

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
  /** For a village whose postal code fits and whose name explains every word of the text. Must stay below a street. */
  private static final int COMPLETE_VILLAGE_ADDRESS_SCORE = 80;
  private static final int MAX_NAME_SPELLINGS = 32;
  private static final int MIN_NAME_LENGTH = 3;
  private static final int MAX_SHORTENED_NAME = 2;

  /** SIMC kind of locality: a city. */
  static final String CITY_KIND = "96";

  private static final Pattern DASH = Pattern.compile("[\u2010-\u2015\u2212]");
  private static final Pattern POSTAL_CODE = Pattern.compile("(?<![\\p{L}\\p{N}/-])(\\d{2})\\s*-\\s*(\\d{3})(?![\\p{N}/-])");
  /** "59700": accepted only when such a code exists, because a house number may have five digits too. */
  private static final Pattern POSTAL_CODE_WITHOUT_DASH = Pattern.compile("(?<![\\p{L}\\p{N}/-])(\\d{2})(\\d{3})(?![\\p{L}\\p{N}/-])");
  private static final Pattern COUNTRY = Pattern.compile(
      "(?iu)(?:[,;]\\s*(?:polska|poland|pl|rp)|(?<=\\d\\p{L}?)\\s+(?:polska|poland)|\\s+pl)[\\s.]*$");
  private static final Pattern SPACED_SLASH = Pattern.compile("(\\d[A-Za-z]?)\\s*/\\s*(\\d)");
  /** "12 A" is the building 12A, but "7 m 3" is a flat, "5 A. Mickiewicza" a patron and "5 w" a preposition. */
  private static final Pattern SPACED_LETTER = Pattern.compile(
      "(?<![\\p{L}\\d])((?:\\d+[A-Za-z]?[/-])?\\d+)[ \\t]+(?![mM][ \\t]*\\d)([A-Za-z&&[^iouwz]])(?![\\p{L}\\p{Nd}.])");
  private static final Pattern APARTMENT = Pattern.compile(
      "(?i)\\b(\\d+[a-z]?(?:/\\d+[a-z]?)?)\\s*,?\\s*(?:mieszkani[ea]|mieszk|m|lokal|lok)(?!\\p{L})\\.?\\s*(?:nr\\.?\\s*)?(\\d+[a-z]?)\\b");
  /** Also "10BL1", "10/A", "109/II" and "5-oficyna", which are in PRG; not "1000-lecia". */
  private static final Pattern HOUSE_NUMBER = Pattern.compile(
      "\\d+\\p{L}{0,3}\\d{0,3}(?:[/-](?:\\d+\\p{L}{0,2}\\d{0,3}|\\p{L}|[IVX]{2,4}|oficyn[ay]))*");
  /** "A8" or "IV-12": a house number only directly after a street. */
  private static final Pattern LETTER_FIRST_HOUSE_NUMBER = Pattern.compile("\\p{L}{1,2}\\d+\\p{L}?|[IVX]{1,5}-\\d+");

  /** Street type words mapped to their spelling in the ULIC register. */
  private static final Map<String, String> STREET_TYPES = Map.ofEntries(
      Map.entry("ul", "ul."), Map.entry("ulica", "ul."),
      Map.entry("al", "al."), Map.entry("aleja", "al."), Map.entry("aleje", "al."),
      Map.entry("pl", "pl."), Map.entry("plac", "pl."),
      Map.entry("os", "os."), Map.entry("osiedle", "os."),
      Map.entry("rondo", "rondo"), Map.entry("bulwar", "bulw."), Map.entry("skwer", "skwer")
  );
  private static final Set<String> NUMBER_WORDS = Set.of("nr", "numer");
  private static final Set<String> COUNTRY_WORDS = Set.of("polska", "poland");
  private static final Set<String> HIGHER_UNIT_WORDS = Set.of("gmina", "gm", "powiat", "pow", "wojewodztwo", "woj");

  private final SimcService simcService;
  private final UlicService ulicService;
  private final PostCodeService postCodeService;

  ParsedAddress parse(String rawAddress) {
    String text = COUNTRY.matcher(DASH.matcher(rawAddress).replaceAll("-")).replaceAll("");
    ParsedAddress.ParsedAddressBuilder result = ParsedAddress.builder();

    Matcher postalMatcher = POSTAL_CODE.matcher(text);
    String postalCode = null;
    boolean postalCodeFound = postalMatcher.find();
    if (!postalCodeFound) {
      postalMatcher = POSTAL_CODE_WITHOUT_DASH.matcher(text);
      while (!postalCodeFound && postalMatcher.find()) {
        postalCodeFound = !postCodeService.getByPostCode(postalMatcher.group(1) + "-" + postalMatcher.group(2), Optional.empty()).isEmpty();
      }
    }
    if (postalCodeFound) {
      postalCode = postalMatcher.group(1) + "-" + postalMatcher.group(2);
      text = text.substring(0, postalMatcher.start()) + " , " + text.substring(postalMatcher.end());
    }
    text = SPACED_LETTER.matcher(text).replaceAll("$1$2");
    text = SPACED_SLASH.matcher(text).replaceAll("$1/$2");
    Matcher apartmentMatcher = APARTMENT.matcher(text);
    if (apartmentMatcher.find()) {
      result.apartmentNumber(apartmentMatcher.group(2));
      text = text.substring(0, apartmentMatcher.end(1)) + " " + text.substring(apartmentMatcher.end());
    }

    List<Token> tokens = withoutCountry(tokenize(text));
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
      boolean complete = best.stream().allMatch(c -> c.street() != null)
          || (best.stream().allMatch(c -> c.street() == null) && !hasUnrecognisedWords(tokens, first, houseNumber));
      boolean differOnlyByCity = sameName && complete && best.stream().allMatch(c -> c.postalScore() > 0);
      return result.ambiguous(true)
          .cityName(sameName ? first.city().getName() : null)
          .candidates(differOnlyByCity ? distinctMatches(best) : List.of())
          .build();
    }

    boolean wrongPostalCode = first.postalScore() == 0 && !postCodeService.getByPostCode(postalCode, Optional.empty()).isEmpty();
    result.city(first.city()).cityName(first.city().getName()).wrongPostalCode(wrongPostalCode);
    if (first.street() != null) {
      boolean otherLocality = wrongPostalCode && isPartOfOtherLocalityName(tokens, first, houseNumber);
      result.unrecognisedWords(otherLocality);
      if (first.street().streets().size() > 1) {
        return result.ambiguous(true).candidates(otherLocality ? List.of() : first.matches().toList()).build();
      }
      return result.street(first.street().street()).streetType(first.street().street().getType()).build();
    }
    return result.unrecognisedWords(hasUnrecognisedWords(tokens, first, houseNumber)).build();
  }

  /**
   * True for "24-100 Góra Pułaska" read as the village Góra: the postal code belongs elsewhere and the next word is unknown.
   * Without the wrong postal code the word is taken for a district, as in "Warszawa Mokotów".
   */
  private static boolean isPartOfOtherLocalityName(List<Token> tokens, Candidate candidate, int houseNumber) {
    Span city = candidate.span();
    return IntStream.of(city.start() - 1, city.end())
        .filter(i -> i >= 0 && i < tokens.size() && i != houseNumber)
        .filter(i -> i < candidate.street().start() || i >= candidate.street().end())
        .mapToObj(tokens::get)
        .anyMatch(token -> token.segment() == city.segment() && token.streetType() == null && !token.isHouseNumber()
            && token.normalized().length() >= MIN_NAME_LENGTH && !HIGHER_UNIT_WORDS.contains(token.normalized()));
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

  private static List<ParsedAddress.Match> distinctMatches(List<Candidate> candidates) {
    Map<List<String>, ParsedAddress.Match> byCodes = new LinkedHashMap<>();
    candidates.stream().flatMap(Candidate::matches).forEach(match -> byCodes.putIfAbsent(
        Arrays.asList(match.city().getSymbol(), match.street() == null ? null : match.street().getSymUl()), match));
    return List.copyOf(byCodes.values());
  }

  /** Drops "Polska" from the end of "Tomisław Polska", but not from "Wola Polska" or "ul. Polska". */
  private List<Token> withoutCountry(List<Token> tokens) {
    int last = tokens.size() - 1;
    if (last < 1 || !COUNTRY_WORDS.contains(tokens.get(last).normalized())) {
      return tokens;
    }
    int segment = tokens.get(last).segment();
    boolean onStreet = tokens.stream().anyMatch(token -> token.segment() == segment && token.streetType() != null);
    Set<String> names = nameSpans(tokens).stream().filter(span -> span.end() > last && span.length() > 1)
        .flatMap(span -> span.names().stream()).collect(Collectors.toSet());
    boolean partOfName = onStreet || names.isEmpty() || !simcService.findByNormalizedNames(names, Optional.empty()).isEmpty();
    return partOfName ? tokens : tokens.subList(0, last);
  }

  private static String textAt(List<Token> tokens, int index) {
    return index < 0 ? null : tokens.get(index).text();
  }

  private List<Candidate> bestCandidates(List<Token> tokens, String postalCode) {
    List<Span> spans = nameSpans(tokens);
    if (spans.isEmpty()) {
      return List.of();
    }
    // SIMC keeps the dot in "Brzezie k. Sulechowa"
    Set<String> names = spans.stream().flatMap(span -> span.names().stream())
        .flatMap(name -> Stream.of(name, name.replace(" k ", " k. "))).collect(Collectors.toSet());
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
      for (SimcEntity city : span.names().stream().flatMap(name -> citiesByName.getOrDefault(name, List.of()).stream()).toList()) {
        StreetMatch street = matchStreet(tokens, span, streetsByCity.getOrDefault(city.getSymbol(), List.of()));
        if (street != null && !street.typed() && isLongerLocalityName(spans, span, street, citiesByName.keySet())) {
          street = null;
        }
        int postalScore = postalCodeScore(city, postCodes);
        boolean streetPosition = followsStreetType(tokens, span);
        if (streetPosition && street == null && postalScore == 0) {
          continue;
        }
        int score = postalScore + NAME_TOKEN_SCORE * span.length()
            + (street != null ? street.score() : 0)
            + (span.isSpelledLike(tokens, city.getName()) ? EXACT_SPELLING_SCORE : 0)
            - (city.getSymbol().equals(city.getSymbolPod()) ? 0 : LOCALITY_PART_PENALTY)
            - (streetPosition || tokens.get(span.start()).streetType() != null ? STREET_POSITION_PENALTY : 0)
            - (isHouseNumberAt(tokens, span.end(), span.segment()) ? NUMBER_AFTER_NAME_PENALTY : 0);
        // "Tomisław 5, 59-720 Raciborowice": the post office may be in another locality or repeat the same name
        boolean ownPostalCode = postalScore == POSTAL_CODE_LOCALITY_SCORE && isHouseNumberAt(tokens, span.end(), span.segment());
        List<Span> postTowns = spans.stream()
            .filter(other -> other.name().equals(span.name())
                || (ownPostalCode && other.isAnyOf(citiesByName.keySet()) && other.isWholeSegment(tokens)))
            .toList();
        Candidate candidate = new Candidate(city, span, street, score, postalScore, postTowns);
        boolean completeVillageAddress = street == null && postalScore == POSTAL_CODE_LOCALITY_SCORE
            && !hasUnrecognisedWords(tokens, candidate, findHouseNumber(tokens, span, null));
        candidates.add(completeVillageAddress ? candidate.withScore(score + COMPLETE_VILLAGE_ADDRESS_SCORE) : candidate);
      }
    }
    int bestScore = candidates.stream().mapToInt(Candidate::score).max().orElse(0);
    return candidates.stream().filter(c -> c.score() == bestScore).toList();
  }

  /** True when the locality and the street are together a name of another locality: "Bystrzyca Nowa", not Nowa in Bystrzyca. */
  private static boolean isLongerLocalityName(List<Span> spans, Span city, StreetMatch street, Set<String> cityNames) {
    if (city.end() != street.start() && street.end() != city.start()) {
      return false;
    }
    int start = Math.min(city.start(), street.start());
    int end = Math.max(city.end(), street.end());
    return spans.stream().anyMatch(span -> span.start() == start && span.end() == end && span.isAnyOf(cityNames));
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

  static String districtCode(SimcEntity city) {
    return city.getVoivodeship() + city.getDistrict();
  }

  /** Names to look up in ULIC, which may hold the street type inside the name ("Aleje Jerozolimskie", "Plac Wolności"). */
  private static Set<String> streetNames(List<Token> tokens, List<Span> spans) {
    Set<String> names = spans.stream().flatMap(span -> span.names().stream()).collect(Collectors.toSet());
    tokens.stream().filter(token -> token.streetType() != null).map(Token::normalized).forEach(names::add);
    for (Span span : spans) {
      Token previous = span.start() > 0 ? tokens.get(span.start() - 1) : null;
      if (previous != null && previous.segment() == span.segment() && previous.streetType() != null) {
        STREET_TYPES.forEach((word, type) -> {
          if (type.equals(previous.streetType())) {
            span.names().forEach(name -> names.add(word + " " + name));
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
    Map<String, UlicDetails> byCode = new LinkedHashMap<>();
    best.forEach(match -> byCode.putIfAbsent(match.street().getSymUl(), match.street()));
    return best.getFirst().withStreets(List.copyOf(byCode.values()));
  }

  private static StreetMatch matchStreetAt(List<Token> tokens, Span city, UlicDetails street, String typeInName,
                                           List<String> name, int start) {
    int segment = tokens.get(start).segment();
    int end = start + name.size();
    for (int i = start; i < end; i++) {
      Token token = tokens.get(i);
      if (token.segment() != segment || city.contains(i) || !NameAbbreviations.isSameWord(token.normalized(), name.get(i - start))) {
        return null;
      }
    }
    // "Mickiewicza Adama 5", the order used in many official lists
    List<String> secondPart = words(street.getName_2());
    int nameEnd = end;
    while (end < tokens.size() && tokens.get(end).segment() == segment && !city.contains(end)
        && !hasDigit(tokens.get(end).normalized()) && isPartOf(tokens.get(end).normalized(), secondPart)) {
      end++;
    }
    boolean nameEnds = end == tokens.size() || tokens.get(end).segment() != segment || city.contains(end)
        || tokens.get(end).isHouseNumberAfterStreet();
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
    boolean titleInRegister = secondPart.stream().anyMatch(NameAbbreviations::isTitle);
    long fitting = leading.stream().filter(word -> isPartOf(word, secondPart)).count();
    boolean leadingFits = leading.stream()
        .allMatch(word -> isPartOf(word, secondPart) || (!titleInRegister && NameAbbreviations.isTitle(word)));
    boolean numbersPresent = secondPart.stream().filter(AddressParser::hasDigit).allMatch(leading::contains);
    if (!leadingFits || !numbersPresent) {
      return null;
    }

    String typedType = first > 0 && !city.contains(first - 1) ? tokens.get(first - 1).streetType() : null;
    String expectedType = typedType != null ? typedType : "ul.";
    int score = STREET_SCORE + (int) fitting + (end - nameEnd) + name.size() + (expectedType.equals(street.getType()) || expectedType.equals(typeInName) ? 1 : 0);
    return new StreetMatch(List.of(street), first, end, score, typedType != null);
  }

  private static boolean isPartOf(String word, List<String> registerWords) {
    return registerWords.stream().anyMatch(registerWord -> isSameOrShortened(word, registerWord));
  }

  /** The register shortens names too: "gen. Wł. Sikorskiego". */
  private static boolean isSameOrShortened(String word, String registerWord) {
    if (hasDigit(word) || hasDigit(registerWord)) {
      return registerWord.equals(word);
    }
    boolean shortenedInRegister = registerWord.length() <= MAX_SHORTENED_NAME && !NameAbbreviations.isAbbreviation(registerWord)
        && word.startsWith(registerWord);
    return registerWord.startsWith(word) || shortenedInRegister || NameAbbreviations.isSameWord(word, registerWord);
  }

  /** Index of the number right after the street, otherwise of the last number that is not a part of any name. */
  private static int findHouseNumber(List<Token> tokens, Span city, StreetMatch street) {
    if (street != null && street.end() < tokens.size() && tokens.get(street.end()).segment() == tokens.get(street.start()).segment()
        && !(city != null && city.contains(street.end())) && tokens.get(street.end()).isHouseNumberAfterStreet()) {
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
      Set<String> names = Set.of("");
      for (int end = start; end < Math.min(tokens.size(), start + MAX_NAME_TOKENS); end++) {
        Token token = tokens.get(end);
        if (token.segment() != segment) {
          break;
        }
        names = append(names, token.normalized());
        boolean typeOnly = end == start && token.streetType() != null;
        if (names.iterator().next().length() > 1 && !typeOnly && !token.isHouseNumber()) {
          spans.add(new Span(start, end + 1, segment, names));
        }
      }
    }
    return spans;
  }

  /** Adds the word to every name in all its spellings; the first name stays the typed one. */
  private static Set<String> append(Set<String> names, String word) {
    Set<String> spellings = NameAbbreviations.spellings(word);
    Set<String> result = new LinkedHashSet<>();
    for (String spelling : names.size() * spellings.size() > MAX_NAME_SPELLINGS ? Set.of(word) : spellings) {
      names.forEach(name -> result.add(name.isEmpty() ? spelling : name + " " + spelling));
    }
    return result;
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

    boolean isHouseNumberAfterStreet() {
      return isHouseNumber() || LETTER_FIRST_HOUSE_NUMBER.matcher(text).matches();
    }
  }

  /**
   * Words {@code start} (inclusive) to {@code end} (exclusive) of one comma-separated segment.
   *
   * @param names spellings of the name, starting with the typed one
   */
  private record Span(int start, int end, int segment, Set<String> names) {
    String name() {
      return names.iterator().next();
    }

    boolean isAnyOf(Set<String> others) {
      return names.stream().anyMatch(others::contains);
    }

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

  /**
   * @param streets equally good streets, more than one when the text does not tell them apart
   * @param typed   true when a street type precedes the name
   */
  private record StreetMatch(List<UlicDetails> streets, int start, int end, int score, boolean typed) {
    UlicDetails street() {
      return streets.getFirst();
    }

    StreetMatch withStreets(List<UlicDetails> value) {
      return new StreetMatch(value, start, end, score, typed);
    }
  }

  private record Candidate(SimcEntity city, Span span, StreetMatch street, int score, int postalScore,
                           List<Span> postTowns) {
    Candidate withScore(int value) {
      return new Candidate(city, span, street, value, postalScore, postTowns);
    }

    Stream<ParsedAddress.Match> matches() {
      return street == null
          ? Stream.of(new ParsedAddress.Match(city, null))
          : street.streets().stream().map(value -> new ParsedAddress.Match(city, value));
    }

    boolean isInPostTown(List<Token> tokens, int index) {
      return tokens.get(index).streetType() == null && postTowns.stream().anyMatch(town -> town.contains(index));
    }
  }
}
