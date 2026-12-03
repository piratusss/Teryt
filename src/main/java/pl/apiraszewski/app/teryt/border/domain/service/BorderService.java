package pl.apiraszewski.app.teryt.border.domain.service;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.border.domain.mapper.BorderEntityToBorderMapper;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service class for retrieving border information.
 */
@Service
@AllArgsConstructor
@Slf4j
public class BorderService {

  private final BorderRepository borderRepository;

  private final TercService tercService;

  private final BorderEntityToBorderMapper borderEntityToBorderMapper;

  /**
   * Retrieves the borders of voivodeships.
   *
   * @param optionalYear an optional Year representing the specific year for which the voivodeships borders are requested. If not provided, the current year will be used.
   * @return a List of Border objects representing the borders of the voivodeships.
   */
  @Cacheable(value = CacheConfig.CACHE_VOIVODESHIPS_BORDER, key = "#optionalYear != null && #optionalYear.isPresent() ? #optionalYear.get().toString() : 'CURRENT'")
  public List<Border> voivodeships(Optional<Year> optionalYear) {

    Set<TercDetails> voivodeships = tercService.voivodeships(optionalYear);
    Set<TercCode> collect = voivodeships.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  /**
   * Retrieves the borders of districts.
   *
   * @param tercCode      The TercCode object representing the voivodeship part and district part.
   * @param optionalYear An optional Year object representing the year (can be empty).
   * @return A List of Border objects representing the borders of the districts.
   */
  public List<Border> districts(@NotNull TercCode tercCode, Optional<Year> optionalYear) {
    Set<TercDetails> districts = tercService.districts(tercCode, optionalYear);
    Set<TercCode> collect = districts.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  /**
   * Retrieves a list of Border objects representing the communes.
   *
   * @param tercCode      the TercCode object representing the code for the commune's location
   * @param optionalYear  an Optional object representing the year for which the communes should be retrieved (optional)
   * @return a List of Border objects representing the communes
   */
  public List<Border> communes(@NotNull TercCode tercCode, Optional<Year> optionalYear) {
    Set<TercDetails> communes = tercService.communes(tercCode, optionalYear, false);
    Set<TercCode> collect = communes.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  /**
   * Retrieves the Border by the specified TercCode.
   *
   * @param tercCode The TercCode used to retrieve the Border.
   * @param optionalYear Optional parameter representing the year.
   * @return The Border object associated with the specified TercCode.
   */
  public Border getByTercCode(TercCode tercCode, Optional<Year> optionalYear) {
    return getByTercCode(tercCode, optionalYear, 0.0);
  }

  public Border getByTercCode(TercCode tercCode, Optional<Year> optionalYear, double simplify) {
    if (!Double.isFinite(simplify) || simplify < 0.0 || simplify > 10.0) {
      throw new IllegalArgumentException("simplify must be between 0 and 10");
    }
    TercDetails byTercCode = tercService.getByTercCode(tercCode, optionalYear);
    if (byTercCode == null) {
      return null;
    }
    List<BorderEntity> borderEntities;
    if (simplify > 0) {
      borderEntities = borderRepository.findByTercCodeWithTolerance(byTercCode.code().toString(), simplify);
      if (borderEntities == null || borderEntities.isEmpty()) {
        borderEntities = borderRepository.findByTercCodeIn(Collections.singleton(byTercCode.code()));
      }
    } else {
      borderEntities = borderRepository.findByTercCodeIn(Collections.singleton(byTercCode.code()));
    }
    if (borderEntities == null || borderEntities.isEmpty()) {
      return null;
    }
    return borderEntityToBorderMapper.mapBorderEntityToBorder(borderEntities.get(0));
  }

  /**
   * Finds borders containing the given geographical coordinates (latitude, longitude) using PostGIS ST_Contains.
   *
   * @param lat Latitude in WGS84
   * @param lon Longitude in WGS84
   * @return List of Border objects covering this location
   */
  public List<Border> findByCoordinates(double lat, double lon) {
    validateCoordinates(lat, lon);
    List<BorderEntity> entities = borderRepository.findByCoordinates(lon, lat);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(entities);
  }

  /**
   * Finds borders within the given radius (in km) from geographical coordinates using PostGIS ST_DWithin.
   *
   * @param lat Latitude in WGS84
   * @param lon Longitude in WGS84
   * @param radiusKm Radius in kilometers
   * @param limit Maximum number of results
   * @return List of Border objects within radius
   */
  public List<Border> findNearby(double lat, double lon, double radiusKm, int limit) {
    validateCoordinates(lat, lon);
    if (!Double.isFinite(radiusKm) || radiusKm <= 0.0 || radiusKm > 500.0) {
      throw new IllegalArgumentException("radiusKm must be between 0 (exclusive) and 500");
    }
    double radiusMeters = radiusKm * 1000.0;
    int maxLimit = Math.min(Math.max(limit, 1), 50);
    List<BorderEntity> entities = borderRepository.findNearby(lon, lat, radiusMeters, maxLimit);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(entities);
  }

  private void validateCoordinates(double lat, double lon) {
    if (!Double.isFinite(lat) || lat < -90.0 || lat > 90.0) {
      throw new IllegalArgumentException("lat must be between -90 and 90");
    }
    if (!Double.isFinite(lon) || lon < -180.0 || lon > 180.0) {
      throw new IllegalArgumentException("lon must be between -180 and 180");
    }
  }

  /**
   * Finds the TercCode by the given tercCode and optional year.
   *
   * @param tercCode The tercCode to search for.
   *
   * @param optionalYear The optional year to filter the border entities. It is an Optional object
   *                     which may or may not contain a Year object.
   *
   * @return The TercCode value if found, null otherwise.
   */
  public String findByTercCode(String tercCode, Optional<Year> optionalYear) {
    List<BorderEntity> borderEntities = borderRepository.findByTercCode(tercCode);
    if (borderEntities != null && !borderEntities.isEmpty()) {
      return borderEntities.get(0).getTercCode().code();
    }
    return null;
  }

}
