package pl.apiraszewski.app.teryt.verification.domain.service;

import pl.apiraszewski.app.teryt.verification.domain.model.ParsedAddress;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AddressVerificationService {

  private final AddressVerificationRepository repository;
  private final AddressParser addressParser;
  private final TercService tercService;

  private static final int MAX_HOUSE_NUMBERS = 100;
  private static final int MAX_RAW_ADDRESS_LENGTH = 500;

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

    ParsedAddress parsed = addressParser.parse(rawAddress);
    SimcEntity city = parsed.city();
    UlicDetails street = parsed.street();
    String tercCode = city != null ? city.getCode() : null;
    String simcCode = city != null ? city.getSymbol() : null;
    String ulicCode = street != null ? street.getSymUl() : null;
    String houseNumber = parsed.houseNumber();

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
    if (tercCode != null && simcCode != null && houseNumber != null) {
      try {
        Map<String, Boolean> verifyResult = verifyAddressExists(tercCode, simcCode, ulicCode, List.of(houseNumber));
        buildingExists = verifyResult.getOrDefault(houseNumber, false);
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
      status = street != null && houseNumber != null ? "SUCCESS" : "PARTIAL";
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
        .apartmentNumber(parsed.apartmentNumber())
        .tercCode(tercCode)
        .voivodeship(voivodeship)
        .district(district)
        .commune(commune)
        .buildingExists(buildingExists)
        .status(status)
        .build();
  }
}
