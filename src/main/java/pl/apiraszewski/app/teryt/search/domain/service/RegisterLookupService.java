package pl.apiraszewski.app.teryt.search.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.search.domain.model.FoundRecords;
import pl.apiraszewski.app.teryt.search.domain.model.LocalityMatch;
import pl.apiraszewski.app.teryt.search.domain.model.PostalCodeLocality;
import pl.apiraszewski.app.teryt.search.domain.model.RegisterArea;
import pl.apiraszewski.app.teryt.search.domain.model.StreetMatch;
import pl.apiraszewski.app.teryt.search.domain.model.repository.RegisterLookupRepository;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Finds localities, streets and postal codes by name or code. Exact names win: when there are any, names that only
 * contain the phrase are left out. Letter case and Polish diacritics do not matter.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegisterLookupService {

  public static final int MAX_PHRASE_LENGTH = 100;
  private static final int MIN_PHRASE_LENGTH = 2;

  private static final Pattern STREET_TYPE = Pattern.compile("^(?:ul|al|pl|os|ulica|aleja|plac|osiedle)(?:\\.\\s*|\\s+)");
  private static final Pattern PUNCTUATION = Pattern.compile("[.\"']");
  private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\d]+");
  private static final Pattern LIKE_WILDCARDS = Pattern.compile("[\\\\%_]");
  private static final Pattern POSTAL_CODE = Pattern.compile("\\d{2}-\\d{3}");
  private static final Pattern STREET_CODE = Pattern.compile("\\d{5}");

  private final RegisterLookupRepository repository;

  public FoundRecords<LocalityMatch> findLocalities(String name, RegisterArea area, int limit) {
    String pattern = escape(normalize(name));
    FoundRecords<LocalityMatch> exact = repository.findLocalities(pattern, area, limit);
    return exact.total() > 0 ? exact : repository.findLocalities("%" + pattern + "%", area, limit);
  }

  /** Names of communes by TERC code; unknown codes are left out. */
  public Map<String, String> findCommuneNames(Collection<String> tercCodes) {
    return repository.findCommuneNames(tercCodes);
  }

  /** Names of localities by SIMC code; unknown codes are left out. */
  public Map<String, String> findLocalityNames(Collection<String> simcCodes) {
    return repository.findLocalityNames(simcCodes);
  }

  public Optional<LocalityMatch> findLocality(String simcCode) {
    return repository.findLocality(simcCode).stream().findFirst();
  }

  /**
   * @param name name of the street, may be empty only when the area is a single locality or commune
   */
  public FoundRecords<StreetMatch> findStreets(String name, RegisterArea area, int limit) {
    if (name == null || name.isBlank()) {
      if (area.simcCode() == null && (area.tercCode() == null || area.tercCode().length() < 7)) {
        throw new IllegalArgumentException("A street name, a locality or a commune is required");
      }
      return repository.findStreets("%", "%", area, limit);
    }
    String phrase = PUNCTUATION.matcher(STREET_TYPE.matcher(normalize(name)).replaceFirst("")).replaceAll("").trim();
    String[] words = NOT_WORD.split(phrase);
    if (words.length == 0) {
      return FoundRecords.none();
    }
    String lastWord = "%" + words[words.length - 1] + "%";
    String pattern = escape(phrase);
    FoundRecords<StreetMatch> exact = repository.findStreets(pattern, lastWord, area, limit);
    return exact.total() > 0 ? exact : repository.findStreets("%" + pattern + "%", lastWord, area, limit);
  }

  public FoundRecords<PostalCodeLocality> findPostalCodeLocalities(String postalCode, int limit) {
    return repository.findPostalCodeLocalities(requirePostalCode(postalCode), limit);
  }

  public List<String> findPostalCodeStreets(String postalCode, String simcCode, int limit) {
    return repository.findPostalCodeStreets(requirePostalCode(postalCode), simcCode, limit);
  }

  /**
   * @param ulicCode {@code null} for all codes of the locality
   */
  public FoundRecords<String> findPostalCodes(String simcCode, String ulicCode, int limit) {
    RegisterArea area = new RegisterArea(null, simcCode);
    if (area.isWholeCountry()) {
      throw new IllegalArgumentException("simcCode is required");
    }
    String street = ulicCode == null || ulicCode.isBlank() ? null : ulicCode.trim();
    if (street != null && !STREET_CODE.matcher(street).matches()) {
      throw new IllegalArgumentException("ulicCode must have 5 digits");
    }
    return repository.findPostalCodes(area.simcCode(), street, limit);
  }

  private static String requirePostalCode(String postalCode) {
    String trimmed = postalCode == null ? "" : postalCode.trim();
    if (!POSTAL_CODE.matcher(trimmed).matches()) {
      throw new IllegalArgumentException("Postal code must have the form 00-000");
    }
    return trimmed;
  }

  private static String normalize(String phrase) {
    String trimmed = phrase == null ? "" : phrase.trim();
    if (trimmed.length() < MIN_PHRASE_LENGTH || trimmed.length() > MAX_PHRASE_LENGTH) {
      throw new IllegalArgumentException("Name must have between " + MIN_PHRASE_LENGTH + " and " + MAX_PHRASE_LENGTH + " characters");
    }
    return trimmed.toLowerCase(Locale.ROOT);
  }

  private static String escape(String phrase) {
    return LIKE_WILDCARDS.matcher(phrase).replaceAll("\\\\$0");
  }
}
