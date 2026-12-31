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
import pl.apiraszewski.app.teryt.verification.domain.model.GeoPoint;
import pl.apiraszewski.app.teryt.verification.domain.model.HouseNumber;
import pl.apiraszewski.app.teryt.verification.domain.model.ParsedAddress;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressLocationRepository;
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
  private final AddressTypoCorrector typoCorrector;
  private final TercService tercService;
  private final SimcService simcService;
  private final BuildingImportRepository buildingImportRepository;
  private final AddressLocationRepository locationRepository;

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

    ResolvedAddress original = resolve(addressParser.parse(rawAddress));
    Optional<ResolvedAddress> correction = correctTypo(rawAddress, original.parsed());
    ResolvedAddress address = correction.orElse(original);
    ParsedAddress parsed = address.parsed();
    SimcEntity city = address.city();
    UlicDetails street = address.street();
    BuildingCheck building = address.building();
    String tercCode = city != null ? city.getCode() : null;
    String simcCode = city != null ? city.getSymbol() : null;
    String ulicCode = street != null ? street.getSymUl() : null;
    String houseNumber = building.houseNumber();
    String apartmentNumber = building.apartmentNumber();
    Boolean buildingExists = building.exists();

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

    boolean confirmed = Boolean.TRUE.equals(buildingExists);
    String citySymbol = confirmed ? simcService.cityOf(city).getSymbol() : null;
    List<String> buildingPostalCodes = confirmed
        ? locationRepository.findPostalCodes(citySymbol, ulicCode, HouseNumber.normalize(houseNumber))
        : List.of();
    boolean matchesBuilding = buildingPostalCodes.contains(parsed.postalCode() == null ? "" : parsed.postalCode());
    // the code of the building is the best evidence; without it only the commune can be compared
    boolean wrongPostalCode = buildingPostalCodes.isEmpty() ? parsed.wrongPostalCode() : parsed.postalCode() != null && !matchesBuilding;
    String buildingPostalCode = matchesBuilding ? parsed.postalCode() : buildingPostalCodes.stream().findFirst().orElse(null);

    String status;
    if (address.ambiguous()) {
      status = "AMBIGUOUS";
    } else if (city == null) {
      status = "NOT_FOUND";
    } else {
      // a confirmed address without a street is complete: many localities have house numbers only
      boolean complete = street != null ? houseNumber != null : confirmed;
      // a corrected typo is a guess and a postal code of another place a contradiction, so the client has to decide
      boolean certain = !parsed.unrecognisedWords() && !wrongPostalCode && correction.isEmpty();
      status = complete && certain ? "SUCCESS" : "PARTIAL";
    }

    GeoPoint location = confirmed
        ? locationRepository.findBuilding(citySymbol, ulicCode, HouseNumber.normalize(houseNumber)).orElse(null)
        : null;

    return AddressParseResult.builder()
        .rawAddress(rawAddress)
        .postalCode(parsed.postalCode())
        .cityName(city != null ? city.getName() : parsed.cityName())
        .simcCode(simcCode)
        .streetName(street != null ? street.getStreetName() : null)
        .streetType(street != null ? street.getType() : parsed.streetType())
        .ulicCode(ulicCode)
        .houseNumber(houseNumber)
        .apartmentNumber(apartmentNumber)
        .tercCode(tercCode)
        .voivodeship(voivodeship)
        .district(district)
        .commune(commune)
        .buildingExists(buildingExists)
        .status(status)
        .latitude(location != null ? location.latitude() : null)
        .longitude(location != null ? location.longitude() : null)
        .corrected(correction.isPresent())
        .wrongPostalCode(wrongPostalCode)
        .buildingPostalCode(buildingPostalCode)
        .build();
  }

  /** Checks the building and uses it to choose between equally good places. */
  private ResolvedAddress resolve(ParsedAddress parsed) {
    if (parsed.city() != null && !parsed.ambiguous() && !parsed.unrecognisedWords()) {
      return new ResolvedAddress(parsed, parsed.city(), parsed.street(), checkBuilding(parsed.city(), parsed.street(), parsed), false);
    }
    List<ResolvedAddress> confirmed = parsed.candidates().stream()
        .map(match -> new ResolvedAddress(parsed, match.city(), match.street(), checkBuilding(match.city(), match.street(), parsed), false))
        .filter(ResolvedAddress::isConfirmed)
        .toList();
    if (confirmed.size() == 1) {
      return confirmed.getFirst();
    }
    BuildingCheck unchecked = new BuildingCheck(parsed.houseNumber(), parsed.apartmentNumber(), null);
    return new ResolvedAddress(parsed, parsed.city(), parsed.street(), unchecked, parsed.ambiguous());
  }

  /** Accepts a corrected typo only when it leads to exactly one existing building. */
  private Optional<ResolvedAddress> correctTypo(String rawAddress, ParsedAddress parsed) {
    Map<String, ResolvedAddress> confirmed = new LinkedHashMap<>();
    typoCorrector.propose(rawAddress, parsed).stream()
        .map(this::resolve)
        .filter(ResolvedAddress::isConfirmed)
        .forEach(address -> confirmed.put(address.codes(), address));
    return confirmed.size() == 1 ? confirmed.values().stream().findFirst() : Optional.empty();
  }

  private record ResolvedAddress(ParsedAddress parsed, SimcEntity city, UlicDetails street, BuildingCheck building, boolean ambiguous) {
    boolean isConfirmed() {
      return Boolean.TRUE.equals(building.exists());
    }

    String codes() {
      return city.getSymbol() + "/" + (street != null ? street.getSymUl() : "");
    }
  }

  private record BuildingCheck(String houseNumber, String apartmentNumber, Boolean exists) {
  }

  private BuildingCheck checkBuilding(SimcEntity city, UlicDetails street, ParsedAddress parsed) {
    String houseNumber = parsed.houseNumber();
    BuildingCheck unchecked = new BuildingCheck(houseNumber, parsed.apartmentNumber(), null);
    if (houseNumber == null) {
      return unchecked;
    }
    try {
      // "7/3" can be a building number or flat 3 in building 7, so the flat is assumed only when there is no building 7/3
      String[] parts = parsed.apartmentNumber() == null ? houseNumber.split("/") : new String[0];
      List<String> numbers = parts.length == 2 ? List.of(houseNumber, parts[0]) : List.of(houseNumber);
      String ulic = street != null ? street.getSymUl() : null;
      Map<String, Boolean> result = verifyAddressExists(city.getCode(), city.getSymbol(), ulic, numbers);
      if (Boolean.FALSE.equals(result.get(houseNumber)) && parts.length == 2 && Boolean.TRUE.equals(result.get(parts[0]))) {
        return new BuildingCheck(parts[0], parts[1], true);
      }
      return new BuildingCheck(houseNumber, parsed.apartmentNumber(), result.get(houseNumber));
    } catch (Exception e) {
      log.warn("Could not verify building existence: {}", e.getMessage());
      return unchecked;
    }
  }
}
