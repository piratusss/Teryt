package pl.apiraszewski.app.teryt.verification.domain.service;

import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicService;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AddressVerificationService {

  private final AddressVerificationRepository repository;
  private final SimcService simcService;
  private final UlicService ulicService;
  private final TercService tercService;

  private static final int MAX_HOUSE_NUMBERS = 100;
  private static final int MAX_RAW_ADDRESS_LENGTH = 500;
  private static final int MAX_PARSE_TOKENS = 20;

  public Map<String, Boolean> verifyAddressExists(String teryt, String simc, String ulic, @NotNull List<String> houseNumbers) {
    if (houseNumbers == null || houseNumbers.isEmpty() || houseNumbers.size() > MAX_HOUSE_NUMBERS) {
      throw new IllegalArgumentException("houseNumbers must contain between 1 and " + MAX_HOUSE_NUMBERS + " entries");
    }

    List<BuildingExistsProjection> addressesExistenceResults = repository.verifyAddressExists(
        teryt,
        simc,
        ulic,
        houseNumbers
    );

    Map<String, Boolean> results = houseNumbers.stream()
        .distinct()
        .collect(Collectors.toMap(Function.identity(), houseNo -> false, (existing, replacement) -> existing));

    addressesExistenceResults.forEach(projection -> results.put(projection.getHouseNo(), projection.getExists()));

    return results;
  }

  /**
   * Intelligently parses raw address text, resolves TERC, SIMC and ULIC entities,
   * and verifies whether the building exists in the national register.
   *
   * @param rawAddress Unstructured address string (e.g. "ul. Marszalkowska 10/12, 00-001 Warszawa")
   * @return AddressParseResult with structured components and verification flag
   */
  public AddressParseResult parseAndVerifyAddress(String rawAddress) {
    if (rawAddress == null || rawAddress.trim().isEmpty()) {
      return AddressParseResult.builder()
          .rawAddress(rawAddress)
          .status("EMPTY_INPUT")
          .build();
    }
    if (rawAddress.length() > MAX_RAW_ADDRESS_LENGTH) {
      throw new IllegalArgumentException("rawAddress must not exceed " + MAX_RAW_ADDRESS_LENGTH + " characters");
    }

    String text = rawAddress.trim();

    // 1. Extract postal code: \b\d{2}-\d{3}\b
    String postalCode = null;
    Matcher postMatcher = Pattern.compile("\\b(\\d{2}-\\d{3})\\b").matcher(text);
    if (postMatcher.find()) {
      postalCode = postMatcher.group(1);
      text = text.replace(postalCode, " ").trim();
    }

    // 2. Extract house number (e.g. "10/12", "15A", "5", "20 m. 5")
    String houseNumber = null;
    Matcher houseMatcher = Pattern.compile("(?i)(?:nr\\s+)?(\\d+[A-Za-z]?(?:\\s*[/m.]\\s*\\d+[A-Za-z]?)?)(?:\\s*,|\\s*$|\\s)").matcher(text);
    if (houseMatcher.find()) {
      houseNumber = houseMatcher.group(1).trim();
      text = text.substring(0, houseMatcher.start()) + " " + text.substring(houseMatcher.end());
    }

    // 3. Extract street prefix: ul., al., pl., os., etc.
    String streetType = null;
    Matcher typeMatcher = Pattern.compile("(?i)\\b(ul\\.|al\\.|pl\\.|os\\.|aleja|aleje|ulica|plac|osiedle|rondo|bulwar|skwer)\\s*").matcher(text);
    if (typeMatcher.find()) {
      streetType = typeMatcher.group(1).trim();
      text = text.substring(0, typeMatcher.start()) + " " + text.substring(typeMatcher.end());
    }

    // 4. Clean tokens and identify city and street
    String cleaned = text.replaceAll("[^\\p{L}\\p{Nd}\\s-]", " ").trim();
    String[] parts = cleaned.split("\\s*,\\s*|\\s{2,}");
    if (parts.length == 1 && parts[0].contains(" ")) {
      String[] spaceTokens = parts[0].split("\\s+");
      if (spaceTokens.length >= 2) {
        parts = spaceTokens;
      }
    }

    SimcEntity matchedCity = null;
    UlicDetails matchedStreet = null;
    int maxParts = Math.min(parts.length, MAX_PARSE_TOKENS);

    // Look for city match
    for (int i = 0; i < maxParts; i++) {
      String candidate = parts[i].trim();
      if (candidate.length() >= 2) {
        List<SimcEntity> cities = simcService.findByName(candidate, Optional.empty());
        if (!cities.isEmpty()) {
          matchedCity = cities.get(0);
          break;
        }
      }
    }

    if (matchedCity == null) {
      for (int i = 0; i < maxParts; i++) {
        String candidate = parts[i].trim();
        if (candidate.length() >= 3) {
          List<SimcEntity> cities = simcService.autocompleteByName(candidate, Optional.empty(), 5);
          if (!cities.isEmpty()) {
            matchedCity = cities.get(0);
            break;
          }
        }
      }
    }

    // Look for street match within city
    if (matchedCity != null) {
      for (int i = 0; i < maxParts; i++) {
        String candidate = parts[i].trim();
        if (candidate.equalsIgnoreCase(matchedCity.getName())) {
          continue;
        }
        if (candidate.length() >= 2) {
          Optional<UlicDetails> streetOpt = ulicService.findBySymAndName(matchedCity.getSymbol(), candidate, Optional.empty());
          if (streetOpt.isPresent()) {
            matchedStreet = streetOpt.get();
            break;
          }
        }
      }
    }

    // Hierarchy details
    String tercCode = matchedCity != null ? matchedCity.getCode() : null;
    String cityName = matchedCity != null ? matchedCity.getName() : null;
    String simcCode = matchedCity != null ? matchedCity.getSymbol() : null;
    String streetName = matchedStreet != null ? matchedStreet.getName_1() : null;
    String ulicCode = matchedStreet != null ? matchedStreet.getSymUl() : null;
    if (matchedStreet != null && streetType == null) {
      streetType = matchedStreet.getType();
    }

    String voivodeship = null;
    String district = null;
    String commune = null;

    if (tercCode != null) {
      TercDetails terc = tercService.getByTercCode(new TercCode(tercCode), Optional.empty());
      if (terc != null) {
        commune = terc.name();
      }
      TercCode tc = new TercCode(tercCode);
      TercDetails voiTerc = tercService.getByTercCode(tc.voivodeship(), Optional.empty());
      if (voiTerc != null) {
        voivodeship = voiTerc.name();
      }
      tc.district().ifPresent(d -> {
        TercDetails distTerc = tercService.getByTercCode(d, Optional.empty());
        if (distTerc != null) {
          // dist name
        }
      });
    }

    // Building existence verification
    Boolean buildingExists = null;
    if (tercCode != null && simcCode != null && houseNumber != null) {
      try {
        Map<String, Boolean> verifyResult = verifyAddressExists(tercCode, simcCode, ulicCode, List.of(houseNumber));
        buildingExists = verifyResult.getOrDefault(houseNumber, false);
      } catch (Exception e) {
        log.warn("Could not verify building existence: {}", e.getMessage());
      }
    }

    String status = "NOT_FOUND";
    if (matchedCity != null) {
      if (matchedStreet != null && houseNumber != null) {
        status = "SUCCESS";
      } else {
        status = "PARTIAL";
      }
    }

    return AddressParseResult.builder()
        .rawAddress(rawAddress)
        .postalCode(postalCode)
        .cityName(cityName)
        .simcCode(simcCode)
        .streetName(streetName)
        .streetType(streetType)
        .ulicCode(ulicCode)
        .houseNumber(houseNumber)
        .tercCode(tercCode)
        .voivodeship(voivodeship)
        .district(district)
        .commune(commune)
        .buildingExists(buildingExists)
        .status(status)
        .build();
  }
}
