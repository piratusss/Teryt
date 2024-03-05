package pl.apiraszewski.app.teryt.ulic.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UlicService {

  private final UlicRepository repository;

  public Set<UlicDetails> voivodeshipStreets(String voivodeshipId, Optional<Year> year) {
    final Set<UlicEntity> voivodeshipStreets = repository.findByVoivodeshipAndIdYear(voivodeshipId, getYear(year));
    return voivodeshipStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  public Set<UlicDetails> districtStreets(String voivodeshipId, String districtId, Optional<Year> year) {
    final Set<UlicEntity> districtStreets = repository.findByVoivodeshipAndDistrictAndIdYear(voivodeshipId, districtId.substring(2), getYear(year));
    return districtStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  public Set<UlicDetails> communesStreets(String communityId, Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findByCodeAndIdYear(communityId, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  public Set<UlicDetails> streetsByTercCode(String tercCode) {
    final Set<UlicEntity> communityStreets = repository.findByCode(tercCode);
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  public Set<UlicDetails> streetsBySymAndYear(String sym, Optional<Year> year) {
    final Set<UlicEntity> communityStreets = repository.findByIdSymAndIdYear(sym, getYear(year));
    return communityStreets.stream()
        .map(UlicEntity::toUlicDetails)
        .collect(Collectors.toSet());
  }

  private Year getYear(Optional<Year> optionalYear) {
    Year year = Year.now();
    if (optionalYear.isPresent()) {
      if (!repository.existsByIdYear(optionalYear.get())) {
        throw new YearDataNotExistsException("Not found data in ULIC for year: " + optionalYear.get(), UUID.randomUUID());
      } else {
        year = optionalYear.get();
      }
    } else {
      if (!repository.existsByIdYear(year)) {
        List<Integer> allYearOrderByYear = repository.getAllYearOrderByYear();
        year = Year.of(allYearOrderByYear.get(0));
      }
    }
    return year;
  }

  public Optional<UlicDetails> getByUlicCode(String simcCode, String ulicCode, Optional<Year> year) {
    Optional<UlicEntity> byIdSymAndIdSymUlAndIdYear = repository.findByIdSymAndIdSymUlAndIdYear(simcCode, ulicCode, getYear(year));
    return byIdSymAndIdSymUlAndIdYear.isEmpty() ? Optional.empty() : Optional.of(byIdSymAndIdSymUlAndIdYear.get().toUlicDetails());
  }
}
