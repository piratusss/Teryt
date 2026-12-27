package pl.apiraszewski.app.teryt.verification.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.model.GeoPoint;
import pl.apiraszewski.app.teryt.verification.domain.model.GeocodingPrecision;
import pl.apiraszewski.app.teryt.verification.domain.model.ReverseGeocodingResult;
import pl.apiraszewski.app.teryt.verification.domain.model.ReverseGeocodingResult.Commune;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressLocationRepository;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository;

import java.util.Optional;

/**
 * Turns addresses into coordinates and back, using official data only.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AddressGeocodingService {

  public static final double MAX_RADIUS_M = 1000.0;
  public static final int MAX_ADDRESSES = 20;

  private final AddressLocationRepository locationRepository;
  private final BuildingImportRepository buildingImportRepository;
  private final AddressVerificationService verificationService;
  private final SimcService simcService;

  /**
   * Finds addresses around a point, nearest first.
   */
  public ReverseGeocodingResult reverse(double lat, double lon, double radiusM, int limit) {
    requireRange("lat", lat, 90.0);
    requireRange("lon", lon, 180.0);
    if (!Double.isFinite(radiusM) || radiusM <= 0.0 || radiusM > MAX_RADIUS_M) {
      throw new IllegalArgumentException("radiusM must be between 0 (exclusive) and " + (int) MAX_RADIUS_M);
    }
    Optional<Commune> commune = locationRepository.findCommune(lat, lon);
    boolean checked = commune.map(unit -> buildingImportRepository.isImported(unit.tercCode().substring(0, 2))).orElse(false);
    return new ReverseGeocodingResult(lat, lon, commune.orElse(null), checked,
        locationRepository.findNearest(lat, lon, radiusM, Math.clamp(limit, 1, MAX_ADDRESSES)));
  }

  /**
   * Finds coordinates of an address: of the building, otherwise of the street, otherwise of the locality.
   */
  public AddressGeocodingResult geocode(String rawAddress) {
    AddressParseResult address = verificationService.parseAndVerifyAddress(rawAddress);
    if (address.latitude() != null) {
      return new AddressGeocodingResult(GeocodingPrecision.BUILDING, address.latitude(), address.longitude(), address);
    }
    if (address.simcCode() == null) {
      return new AddressGeocodingResult(GeocodingPrecision.NONE, null, null, address);
    }
    if (address.ulicCode() != null) {
      String city = simcService.findCurrentBySymbol(address.simcCode()).map(simcService::cityOf).map(SimcEntity::getSymbol)
          .orElse(address.simcCode());
      Optional<GeoPoint> street = locationRepository.findStreet(city, address.ulicCode());
      if (street.isPresent()) {
        return result(GeocodingPrecision.STREET, street.get(), address);
      }
    }
    return locationRepository.findLocality(address.simcCode())
        .map(point -> result(GeocodingPrecision.LOCALITY, point, address))
        .orElseGet(() -> new AddressGeocodingResult(GeocodingPrecision.NONE, null, null, address));
  }

  private static AddressGeocodingResult result(GeocodingPrecision precision, GeoPoint point, AddressParseResult address) {
    return new AddressGeocodingResult(precision, point.latitude(), point.longitude(), address);
  }

  private static void requireRange(String name, double value, double max) {
    if (!Double.isFinite(value) || Math.abs(value) > max) {
      throw new IllegalArgumentException("%s must be between -%2$.0f and %2$.0f".formatted(name, max));
    }
  }
}
