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
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.model.HouseNumber;
import pl.apiraszewski.app.teryt.verification.domain.model.ParsedAddress;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AddressVerificationService {

  private final AddressVerificationRepository repository;
  private final AddressParser addressParser;
  private final TercService tercService;
  private final SimcService simcService;
  private final BuildingImportRepository buildingImportRepository;

  private static final int MAX_HOUSE_NUMBERS = 100;
  private static final int VOIVODESHIP_CODE_LENGTH = 2;
  private static final int COMMUNE_CODE_LENGTH = 6;
  private static final int MAX_RAW_ADDRESS_LENGTH = 500;

  /**
   * Checks house numbers against the official PRG addresses.
   *
   * @param teryt commune code, compared without its last digit: PRG and SIMC mark the parts of urban-rural communes differently
   * @param simc  locality, or a district of a city that PRG treats as one locality
   * @param ulic  street, blank for addresses without a street
   * @return result per given house number, {@code null} when the addresses of the voivodeship were not
   *     imported, or PRG has no addresses under the given part of a locality
   */
  public Map<String, Boolean> verifyAddressExists(String teryt, String simc, String ulic, @NotNull List<String> houseNumbers) {
    if (houseNumbers == null || houseNumbers.isEmpty() || houseNumbers.size() > MAX_HOUSE_NUMBERS) {
      throw new IllegalArgumentException("houseNumbers must contain between 1 and " + MAX_HOUSE_NUMBERS + " entries");
    }

    Optional<SimcEntity> place = simcService.findCurrentBySymbol(simc);
    String voivodeship = prefix(place.map(SimcEntity::getCode).orElse(teryt), VOIVODESHIP_CODE_LENGTH);
    boolean checkable = buildingImportRepository.isImported(voivodeship)
        && (place.isEmpty() || !isPartWithoutAddresses(simcService.cityOf(place.get())));
    Set<String> existing = checkable && place.isPresent()
        ? findExisting(teryt, place.get(), ulic, houseNumbers)
        : Set.of();

    Map<String, Boolean> results = new LinkedHashMap<>();
    for (String number : houseNumbers) {
      results.put(number, checkable ? existing.contains(HouseNumber.normalize(number)) : null);
    }
    return results;
  }

  /** PRG lists buildings of many parts of localities (hamlets, estates) under the main locality only. */
  private boolean isPartWithoutAddresses(SimcEntity place) {
    return !place.getSymbol().equals(place.getSymbolPod()) && !repository.hasAddresses(place.getSymbol());
  }

  private Set<String> findExisting(String teryt, SimcEntity place, String ulic, List<String> houseNumbers) {
    SimcEntity city = simcService.cityOf(place);
    String commune = prefix(teryt, COMMUNE_CODE_LENGTH);
    if (!commune.equals(prefix(place.getCode(), COMMUNE_CODE_LENGTH)) && !commune.equals(prefix(city.getCode(), COMMUNE_CODE_LENGTH))) {
      return Set.of();
    }
    Set<String> normalized = houseNumbers.stream().map(HouseNumber::normalize).collect(Collectors.toSet());
    return ulic == null || ulic.isBlank()
        ? repository.findWithoutStreet(city.getSymbol(), normalized)
        : repository.findOnStreet(city.getSymbol(), ulic, normalized);
  }

  private static String prefix(String code, int length) {
    return code.substring(0, Math.min(length, code.length()));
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

    ParsedAddress parsed = addressParser.parse(rawAddress);
    SimcEntity city = parsed.city();
    UlicDetails street = parsed.street();
    String tercCode = city != null ? city.getCode() : null;
    String simcCode = city != null ? city.getSymbol() : null;
    String ulicCode = street != null ? street.getSymUl() : null;
    String houseNumber = parsed.houseNumber();
    String apartmentNumber = parsed.apartmentNumber();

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
      district = tc.district()
          .map(code -> tercService.getByTercCode(code, Optional.empty()))
          .map(TercDetails::name)
          .orElse(null);
    }

    // Building existence verification
    Boolean buildingExists = null;
    if (tercCode != null && simcCode != null && houseNumber != null && !parsed.unrecognisedWords()) {
      try {
        // "7/3" can be a building number or flat 3 in building 7, so the flat is assumed only when there is no building 7/3
        String[] parts = apartmentNumber == null ? houseNumber.split("/") : new String[0];
        List<String> candidates = parts.length == 2 ? List.of(houseNumber, parts[0]) : List.of(houseNumber);
        Map<String, Boolean> verifyResult = verifyAddressExists(tercCode, simcCode, ulicCode, candidates);
        buildingExists = verifyResult.get(houseNumber);
        if (Boolean.FALSE.equals(buildingExists) && parts.length == 2 && Boolean.TRUE.equals(verifyResult.get(parts[0]))) {
          houseNumber = parts[0];
          apartmentNumber = parts[1];
          buildingExists = true;
        }
      } catch (Exception e) {
        log.warn("Could not verify building existence: {}", e.getMessage());
      }
    }

    String status;
    if (parsed.ambiguous()) {
      status = "AMBIGUOUS";
    } else if (city == null) {
      status = "NOT_FOUND";
    } else {
      // a confirmed address without a street is complete: many localities have house numbers only
      boolean complete = street != null ? houseNumber != null : Boolean.TRUE.equals(buildingExists);
      status = complete ? "SUCCESS" : "PARTIAL";
    }

    return AddressParseResult.builder()
        .rawAddress(rawAddress)
        .postalCode(parsed.postalCode())
        .cityName(parsed.cityName())
        .simcCode(simcCode)
        .streetName(street != null ? street.getStreetName() : null)
        .streetType(parsed.streetType())
        .ulicCode(ulicCode)
        .houseNumber(houseNumber)
        .apartmentNumber(apartmentNumber)
        .tercCode(tercCode)
        .voivodeship(voivodeship)
        .district(district)
        .commune(commune)
        .buildingExists(buildingExists)
        .status(status)
        .build();
  }
}
