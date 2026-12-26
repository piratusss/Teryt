package pl.apiraszewski.app.teryt.terc.domain.service;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.terc.domain.model.CommuneDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.TercStatistics;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.CommuneProjection;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

import pl.apiraszewski.app.teryt.terc.domain.model.TercTreeNode;

import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.StringUtils.isNotBlank;

/**
 * Represents a service class for retrieving TERC (Teritorial Division of Poland) details.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class TercService {

  private final TercRepository repository;

  private final TercYearRepository tercYearRepository;

  /**
   * Retrieves the details of voivodeships.
   *
   * @param optionalYear an optional year representing the specific year for which the voivodeships details are requested. If not provided, the current year will be used.
   *
   * @return a set of TercDetails objects representing the details of the voivodeships.
   */
  @Cacheable(value = CacheConfig.CACHE_VOIVODESHIPS, key = "#optionalYear != null && #optionalYear.isPresent() ? #optionalYear.get().toString() : 'CURRENT'")
  public Set<TercDetails> voivodeships(final Optional<Year> optionalYear) {
    Year year = determineYear(optionalYear);
    return fetchAndMapVoivodeships(year);
  }

  /**
   * Retrieves the details of all districts in a specific voivodeship and year, if provided.
   *
   * @param tercCode The TercCode object representing the voivodeship part.
   * @param optionalYear An optional Year object representing the year (can be empty).
   * @return A Set of TercDetails objects representing the districts.
   */
  public Set<TercDetails> districts(@NotNull final TercCode tercCode, final Optional<Year> optionalYear) {
    final Set<TercEntity> districts = repository.findDistrictsByVoivodeshipAndYear(tercCode.voivodeshipPart(),
        determineYear(optionalYear));
    return districts.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet());
  }

  /**
   * Retrieves the communes belonging to the specified TercCode and optional year.
   *
   * @param tercCode     the TercCode representing the voivodeship, district, and commune.
   * @param optionalYear the Optional representing the year. If present, filters the communes by year.
   * @param simc         the Boolean indicating whether to filter communes by level. If true, only communes
   *                     with level code other than 3 will be returned. If false or null, all communes
   *                     will be returned.
   * @return the Set of TercDetails representing the communes.
   */
  public Set<TercDetails> communes(@NotNull final TercCode tercCode, final Optional<Year> optionalYear, final Boolean simc) {
    Year year = determineYear(optionalYear);
    final Set<TercEntity> communes =
        isNotBlank(tercCode.districtPart()) ? repository.findCommunesByVoivodeshipAndDistrictAndYear(tercCode.voivodeshipPart(),
            tercCode.districtPart(), year) : repository.findCommunesByVoivodeshipAndYearOrderByName(tercCode.voivodeshipPart(), year);
    if (simc == null || simc == false) {
      return communes.stream().map(TercEntity::toTercDetails).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    return communes.stream()
        .map(TercEntity::toTercDetails)
        .filter(tercDetails -> (tercDetails.level().getCode().isPresent() && tercDetails.level().getCode().get() != 3))
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  /**
   * Finds and returns a set of TercDetails objects that match the given partialCode and optionalYear.
   *
   * @param partialCode The partial code to match against. Should be a string containing at least two digits.
   * @param optionalYear An optional Year object to filter the results by. If present, only TercDetails objects with
   *                     a matching year will be included in the result set.
   * @return A set of TercDetails objects that match the given partialCode and optionalYear. If no matching
   *         objects are found, an empty set is returned.
   */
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

  /**
   * Retrieves the TercDetails based on the given TercCode and optional Year.
   *
   * @param tercCode The TercCode to retrieve TercDetails for.
   * @param optionalYear The optional Year to consider for the retrieval. If not provided, the default year will be used.
   * @return The TercDetails object if found, null otherwise.
   */
  @Cacheable(value = CacheConfig.CACHE_TERC_DETAILS, key = "#tercCode.toString() + '_' + (#optionalYear != null && #optionalYear.isPresent() ? #optionalYear.get().toString() : 'CURRENT')", unless = "#result == null")
  public TercDetails getByTercCode(final TercCode tercCode, final Optional<Year> optionalYear) {
    log.debug(" getByTercCode Terc code " + tercCode);
    Year year = determineYear(optionalYear);
    log.debug(" getByTercCode Terc code year  " + year);
    if (tercCode.toString().length() == 6) {
      Set<TercEntity> byId = repository.matchByCode(tercCode.toString(), year.getValue());
      if (byId.isEmpty()) {
        return null;
      } else {
        return byId.stream().findFirst().get().toTercDetails();
      }
    }
    Optional<TercEntity> byId = repository.findByCodeAndYear(tercCode, year);
    if (byId.isPresent()) {
      return byId.get().toTercDetails();
    }
    return null;
  }

  /** Finds the newest area and population of a unit. */
  public Optional<TercStatistics> getStatistics(final TercCode tercCode) {
    return repository.findNewestStatistics(tercCode.code());
  }

  /**
   * Batch resolves names for a collection of TercCodes.
   *
   * @param codes collection of TercCodes to resolve
   * @param optionalYear optional year
   * @return map of code string to name
   */
  public Map<String, String> getNamesByTercCodes(final Collection<TercCode> codes, final Optional<Year> optionalYear) {
    if (codes == null || codes.isEmpty()) {
      return Collections.emptyMap();
    }
    Year year = determineYear(optionalYear);
    List<TercEntity> entities = repository.findByCodesAndYear(codes, year);
    Map<String, String> result = new HashMap<>();
    for (TercEntity entity : entities) {
      result.put(entity.getCode().toString(), entity.getName());
    }
    // For any 6-digit codes that may not have matched exact 7-char padded codes, fallback
    for (TercCode code : codes) {
      String codeStr = code.toString();
      if (!result.containsKey(codeStr)) {
        TercDetails single = getByTercCode(code, optionalYear);
        if (single != null) {
          result.put(codeStr, single.name());
        }
      }
    }
    return result;
  }

  /**
   * Searches for Terc details based on the search name and an optional year.
   *
   * @param search          The search name to filter the results by.
   * @param optionalYear    The optional year to further filter the results by.
   * @param pageable        The page to return.
   * @return A page of TercDetails objects that match the search criteria, ordered by name.
   * @throws IllegalArgumentException if the search name is empty.
   */
  public Slice<TercDetails> search(final Optional<String> search, final Optional<Year> optionalYear, final Pageable pageable) {
    if (search == null || search.isEmpty()) {
      throw new IllegalArgumentException("Search phrase must not be empty");
    }
    String trimmed = search.get().trim();
    if (trimmed.length() < 2 || trimmed.length() > 100) {
      throw new IllegalArgumentException("Search phrase length must be between 2 and 100 characters");
    }
    return repository.searchByName(trimmed, determineYear(optionalYear).getValue(), pageable).map(TercEntity::toTercDetails);
  }

  public List<TercEntity> autocompleteByName(final String phrase, final Optional<Year> optionalYear, final int limit) {
    return repository.autocompleteByName(phrase, determineYear(optionalYear).getValue(), limit);
  }

  /**
   * Retrieves a list of commune details with their parent entities, based on the specified TERC code and optional year.
   *
   * @param terc          an optional TERC code used to filter the communes. If present, the method will only return communes with the specified TERC code.
   * @param optionalYear  an optional year used to filter the communes. If present, the method will only return communes from the specified year.
   * @return the list of commune details, including the TERC code, name, voivodeship, district, and category.
   */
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

  /**
   * Retrieves the full administrative tree (Voivodeships -> Districts -> Communes) for the given year.
   * Cached in Caffeine for sub-millisecond retrieval.
   *
   * @param optionalYear Optional year filter
   * @return List of root tree nodes (Voivodeships with their nested Districts and Communes)
   */
  @Cacheable(value = CacheConfig.CACHE_TERC_TREE, key = "#optionalYear != null && #optionalYear.isPresent() ? #optionalYear.get().toString() : 'CURRENT'")
  public List<TercTreeNode> getTree(final Optional<Year> optionalYear) {
    Year year = determineYear(optionalYear);
    Set<TercEntity> allActive = repository.findActiveByYear(year);

    Map<String, TercTreeNode> voivodeships = new java.util.TreeMap<>();
    Map<String, TercTreeNode> districts = new java.util.TreeMap<>();
    List<TercEntity> communes = new ArrayList<>();

    for (TercEntity entity : allActive) {
      String cat = entity.getCategory() != null ? String.valueOf(entity.getCategory()) : null;
      if (entity.getDistrict() == null && entity.getCommunity() == null) {
        voivodeships.put(entity.getVoivodeship(), TercTreeNode.builder()
            .code(entity.getCode().toString())
            .name(entity.getName())
            .level(entity.toTercDetails().level())
            .category(cat)
            .children(new ArrayList<>())
            .build());
      } else if (entity.getCommunity() == null) {
        String key = entity.getVoivodeship() + entity.getDistrict();
        districts.put(key, TercTreeNode.builder()
            .code(entity.getCode().toString())
            .name(entity.getName())
            .level(entity.toTercDetails().level())
            .category(cat)
            .children(new ArrayList<>())
            .build());
      } else {
        communes.add(entity);
      }
    }

    for (TercEntity commune : communes) {
      String distKey = commune.getVoivodeship() + commune.getDistrict();
      TercTreeNode distNode = districts.get(distKey);
      if (distNode != null) {
        String cat = commune.getCategory() != null ? String.valueOf(commune.getCategory()) : null;
        distNode.getChildren().add(TercTreeNode.builder()
            .code(commune.getCode().toString())
            .name(commune.getName())
            .level(commune.toTercDetails().level())
            .category(cat)
            .build());
      }
    }

    for (Map.Entry<String, TercTreeNode> distEntry : districts.entrySet()) {
      String voiKey = distEntry.getKey().substring(0, 2);
      TercTreeNode voiNode = voivodeships.get(voiKey);
      if (voiNode != null) {
        voiNode.getChildren().add(distEntry.getValue());
      }
    }

    return new ArrayList<>(voivodeships.values());
  }

  /**
   * Retrieves children of a given territorial unit (Voivodeship -> Districts, District -> Communes).
   *
   * @param tercCode Terc code of parent unit
   * @param optionalYear Optional year
   * @return Set of child TercDetails
   */
  public Set<TercDetails> getChildren(final TercCode tercCode, final Optional<Year> optionalYear) {
    String codeStr = tercCode.toString().trim();
    if (codeStr.length() == 2) {
      return districts(tercCode, optionalYear);
    } else if (codeStr.length() == 4) {
      return communes(tercCode, optionalYear, false);
    }
    return Collections.emptySet();
  }

  private Year determineYear(Optional<Year> optionalYear) {
    if (optionalYear.isPresent()) {
      boolean isYearExists = tercYearRepository.existsById(optionalYear.get());
      if (!isYearExists) {
        throw new YearDataNotExistsException("Not found data in TERC for year: " + optionalYear.get(), UUID.randomUUID());
      } else {
        return optionalYear.get();
      }
    } else {
      if (!tercYearRepository.existsById(Year.now())) {
        final List<Year> allYears = tercYearRepository.findAllYearsOrdered();
        if (!allYears.isEmpty()) {
          return allYears.get(allYears.size() - 1);
        }
      }
    }
    return Year.now();
  }

  private Set<TercDetails> fetchAndMapVoivodeships(Year year) {
    Set<TercEntity> voivodeshipsFromRepo = repository.findVoivodeshipsByYear(year);
    return voivodeshipsFromRepo.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet());
  }
}
