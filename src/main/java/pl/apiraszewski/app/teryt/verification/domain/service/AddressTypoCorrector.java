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

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Proposes corrections of one misspelled word. Names are compared only with streets of the recognised locality and with
 * localities of the given postal code, never with the whole register. A proposal is a guess, so the caller must confirm
 * it with an existing building.
 */
@Component
@RequiredArgsConstructor
class AddressTypoCorrector {

  /** Shorter names have too many neighbours. */
  private static final int MIN_NAME_LENGTH = 5;
  private static final int MAX_PROPOSALS = 10;
  private static final Pattern WORD = Pattern.compile("\\p{L}+");

  private final AddressParser parser;
  private final SimcService simcService;
  private final UlicService ulicService;
  private final PostCodeService postCodeService;

  /** Returns the address parsed again with each possible correction, empty when there is nothing to correct. */
  List<ParsedAddress> propose(String rawAddress, ParsedAddress parsed) {
    boolean incomplete = parsed.city() == null || parsed.unrecognisedWords();
    if (!parsed.candidates().isEmpty() || !incomplete || parsed.houseNumber() == null) {
      return List.of();
    }
    Set<String> words = wordsOf(Stream.of(rawAddress));
    Set<String> streetWords = parsed.city() == null ? Set.of() : streetWords(parsed.city());
    Set<String> localityWords = localityWords(parsed.postalCode());

    Set<Correction> corrections = new LinkedHashSet<>();
    for (String word : words) {
      if (streetWords.contains(word) || localityWords.contains(word)) {
        continue;
      }
      localityWords.stream().filter(other -> isTypo(word, other)).forEach(other -> corrections.add(new Correction(word, other)));
      List<String> similar = streetWords.stream().filter(other -> isTypo(word, other)).toList();
      // a street that exists elsewhere is more likely missing here than misspelled
      if (!similar.isEmpty() && !ulicService.existsByNormalizedName(word, Optional.empty())) {
        similar.forEach(other -> corrections.add(new Correction(word, other)));
      }
    }
    if (corrections.size() > MAX_PROPOSALS) {
      return List.of();
    }
    return corrections.stream().map(correction -> parser.parse(correction.apply(rawAddress))).toList();
  }

  private Set<String> streetWords(SimcEntity city) {
    Set<String> symbols = new HashSet<>(Set.of(city.getSymbol()));
    if (AddressParser.CITY_KIND.equals(city.getRm())) {
      simcService.findCityDistricts(Set.of(AddressParser.districtCode(city)), Optional.empty())
          .forEach(district -> symbols.add(district.getSymbol()));
    }
    return wordsOf(ulicService.findByLocalities(symbols, Optional.empty()).stream().map(UlicDetails::getStreetName));
  }

  private Set<String> localityWords(String postalCode) {
    Set<String> symbols = postCodeService.getByPostCode(postalCode, Optional.empty()).stream()
        .map(PostCodeDetails::getSimcCode).filter(Objects::nonNull).collect(Collectors.toSet());
    Collection<String> names = simcService.getNamesBySymbols(symbols, Optional.empty()).values();
    return wordsOf(names.stream());
  }

  private static Set<String> wordsOf(Stream<String> texts) {
    return texts.flatMap(text -> WORD.matcher(text).results()).map(match -> AddressParser.normalize(match.group()))
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  /** One letter added, missing, changed or swapped with the next one; people rarely miss the first letter. */
  static boolean isTypo(String typed, String correct) {
    int difference = correct.length() - typed.length();
    if (typed.equals(correct) || correct.length() < MIN_NAME_LENGTH || Math.abs(difference) > 1 || typed.charAt(0) != correct.charAt(0)) {
      return false;
    }
    int start = 0;
    while (start < Math.min(typed.length(), correct.length()) && typed.charAt(start) == correct.charAt(start)) {
      start++;
    }
    if (difference != 0) {
      return difference > 0
          ? correct.startsWith(typed.substring(start), start + 1)
          : typed.startsWith(correct.substring(start), start + 1);
    }
    boolean changed = typed.substring(start + 1).equals(correct.substring(start + 1));
    boolean swapped = start + 1 < typed.length() && typed.charAt(start) == correct.charAt(start + 1) && typed.charAt(start + 1) == correct.charAt(start)
        && typed.substring(start + 2).equals(correct.substring(start + 2));
    return changed || swapped;
  }

  private record Correction(String typed, String correct) {
    String apply(String rawAddress) {
      return WORD.matcher(rawAddress).replaceAll(match -> Matcher.quoteReplacement(
          AddressParser.normalize(match.group()).equals(typed) ? correct : match.group()));
    }
  }
}
