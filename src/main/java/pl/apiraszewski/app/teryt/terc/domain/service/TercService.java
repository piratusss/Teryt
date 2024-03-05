package pl.apiraszewski.app.teryt.terc.domain.service;

import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheStore;
import pl.apiraszewski.app.teryt.terc.domain.model.CommuneDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.CommuneProjection;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntityPK;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import java.time.Year;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Service
@RequiredArgsConstructor
@Slf4j
public class TercService {

  private final TercRepository repository;

  private final CacheStore<Set<TercDetails>> voivodeshipsCache;

  private final CacheStore<TercDetails> tercDetailsCache;

  private final CacheStore<Year> yearCache;

  /**
   * Retrieves the details of voivodeships.
   *
   * @param optionalYear an optional year representing the specific year for which the voivodeships details are requested. If not provided, the current year will be used.
   *
   * @return a set of TercDetails objects representing the details of the voivodeships.
   */
  public Set<TercDetails> voivodeships(final Optional<Year> optionalYear) {
    Year year = determineYear(optionalYear);
    Set<TercDetails> cachedDetails = voivodeshipsCache.get(year.toString());
    if (cachedDetails != null) {
      return cachedDetails;
    }
    Set<TercDetails> voivodeshipDetails = fetchAndMapVoivodeships(year);
    voivodeshipsCache.add(year.toString(), voivodeshipDetails);
    return voivodeshipDetails;
  }


  /**
   * Retrieves the details of all districts in a specific voivodeship and year, if provided.
   *
   * @param tercCode The TercCode object representing the voivodeship part.
   * @param optionalYear An optional Year object representing the year (can be empty).
   * @return A Set of TercDetails objects representing the districts.
   */
  public Set<TercDetails> districts(@NotNull final TercCode tercCode, final Optional<Year> optionalYear) {

    final Set<TercEntity> districts = repository.findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(tercCode.voivodeshipPart(),
        determineYear(optionalYear));
    return districts.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet());
  }

  public Set<TercDetails> communes(@NotNull final TercCode tercCode, final Optional<Year> optionalYear, final Boolean simc) {
    Year year = determineYear(optionalYear);
    final Set<TercEntity> communes =
        isNotBlank(tercCode.districtPart()) ? repository.findByCommunityIsNotNullAndVoivodeshipAndDistrictAndIdYear(tercCode.voivodeshipPart(),
            tercCode.districtPart(), year) : repository.findByCommunityIsNotNullAndVoivodeshipAndIdYearOrderByName(tercCode.voivodeshipPart(), year);
    if (simc == null || simc == false) {
      return communes.stream().map(TercEntity::toTercDetails).collect(Collectors.toCollection(LinkedHashSet::new));

    }

    return communes.stream()
        .map(TercEntity::toTercDetails)
        .filter(tercDetails -> (tercDetails.level().getCode().isPresent() && tercDetails.level().getCode().get() != 3))
        .collect(Collectors.toCollection(LinkedHashSet::new));

  }

  public Set<TercDetails> match(final String partialCode, final Optional<Year> optionalYear) {
    final Matcher matcher = Pattern.compile("(\\d{2,}+).*").matcher(partialCode);
    if (!matcher.find()) {
      return Collections.emptySet();
    } else {
      final String digits = matcher.group(1);
      Year year = determineYear(optionalYear);
      final Set<TercEntity> entities = repository.matchByCode(digits, year.getValue());
      return entities.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet());
    }
  }

  public TercDetails getByTercCode(final TercCode tercCode, final Optional<Year> optionalYear) {
    log.debug(" getByTercCode Terc code " + tercCode);
    Year year = determineYear(optionalYear);
    log.debug(" getByTercCode Terc code year  " + year);
    TercDetails tercDetails = tercDetailsCache.get(tercCode.toString() + "_" + year);
    if (tercDetails != null) {
      return tercDetails;
    }
    if (tercCode.toString().length() == 6) {
      Set<TercEntity> byId = repository.matchByCode(tercCode.toString(), year.getValue());
      if (byId.isEmpty()) {
        return null;
      } else {
        return byId.stream().findFirst().get().toTercDetails();
      }
    }
    Optional<TercEntity> byId = repository.findById(new TercEntityPK(tercCode, year));
    if (byId.isPresent()) {
      tercDetailsCache.add(tercCode.toString() + "_" + year, byId.get().toTercDetails());
      return byId.get().toTercDetails();
    }
    return null;
  }

  public List<TercDetails> search(final Optional<String> search, final Optional<Year> optionalYear) {
    if (search.isEmpty()) {
      throw new IllegalArgumentException();
    }
    final List<TercEntity> districts = repository.searchByName(search.get(), determineYear(optionalYear).getValue());
    return districts.stream().map(TercEntity::toTercDetails).collect(Collectors.toList());
  }

  public List<CommuneDetails> getCommunesListWithParent(final Optional<String> terc, final Optional<Year> optionalYear) {
    final Year year = determineYear(optionalYear);
    final List<CommuneProjection> districts;
    if (terc.isPresent()) {
      districts = repository.findAllCommuneWithParent(terc.get(), year);
    } else {
      districts = repository.findAllCommune(year);
    }
    final List<CommuneDetails> list = new LinkedList<>();
    for (CommuneProjection communeProjection : districts) {
      list.add(
          new CommuneDetails(communeProjection.getTercCode(), communeProjection.getName(), communeProjection.getVoivodeship(), communeProjection.getDistrict(),
              communeProjection.getCategory()));
    }
    return list;

  }

  private Year determineYear(Optional<Year> optionalYear) {
    if (optionalYear.isPresent()) {
      if (!repository.existsByIdYear(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in TERC for year: " + optionalYear.get(), UUID.randomUUID());
      } else {
        return optionalYear.get();
      }
    } else {
      if (!repository.existsByIdYear(Year.now())) {
        final List<Integer> allYearOrderByYear = repository.getAllYearOrderByYear();
        return Year.of(allYearOrderByYear.get(0));
      }
    }
    return Year.now();
  }


  private Set<TercDetails> fetchAndMapVoivodeships(Year year) {
    Set<TercEntity> voivodeshipsFromRepo = repository.findByDistrictIsNullAndIdYear(year);

    return voivodeshipsFromRepo.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet());
  }
}
