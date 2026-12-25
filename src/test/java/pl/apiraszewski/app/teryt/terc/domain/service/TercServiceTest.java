package pl.apiraszewski.app.teryt.terc.domain.service;

import org.springframework.data.domain.PageRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Year;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

public class TercServiceTest {

  @Test
  public void testDistricts() {
    TercRepository repository = mock(TercRepository.class);
    TercYearRepository tercYearRepository = mock(TercYearRepository.class);
    TercCode tercCode = new TercCode("123456");
    Optional<Year> optionalYear = Optional.of(Year.now());
    TercService tercService = new TercService(repository, tercYearRepository);

    // Create dummy data
    TercEntity tercEntity = new TercEntity();
    tercEntity.setId(UUID.randomUUID());
    tercEntity.setCode(tercCode);
    tercEntity.setYearFrom(optionalYear.get());
    tercEntity.setType("województwo");
    Set<TercEntity> districtEntities = Stream.of(tercEntity).collect(Collectors.toSet());

    when(repository.findDistrictsByVoivodeshipAndYear(tercCode.voivodeshipPart(),
        optionalYear.get())).thenReturn(districtEntities);

    when(tercYearRepository.existsById(any(Year.class))).thenReturn(true);

    Set<TercDetails> districts = tercService.districts(tercCode, optionalYear);

    // assert that the districts are correctly retrieved
    assertEquals(districtEntities.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet()), districts, "District data should match");

    // verify that the repository is called with correct arguments
    verify(repository).findDistrictsByVoivodeshipAndYear(tercCode.voivodeshipPart(), optionalYear.get());
  }

  @Test
  public void communesShouldReturnCommunes() {
    final TercCode tercCode = new TercCode("123456");
    final Set<TercEntity> expectedEntities = Collections.singleton(mock(TercEntity.class));
    final TercDetails expectedDetails = mock(TercDetails.class);
    TercRepository repository = mock(TercRepository.class);
    TercYearRepository tercYearRepository = mock(TercYearRepository.class);
    when(expectedEntities.iterator().next().toTercDetails()).thenReturn(expectedDetails);
    when(repository.findCommunesByVoivodeshipAndDistrictAndYear(anyString(), anyString(), any(Year.class)))
        .thenReturn(expectedEntities);
    when(tercYearRepository.existsById(any(Year.class))).thenReturn(true);
    TercService tercService = new TercService(repository, tercYearRepository);
    Set<TercDetails> tercDetails = tercService.communes(tercCode, Optional.empty(), false);

    assertEquals(1, tercDetails.size());
    assertEquals(expectedDetails, tercDetails.iterator().next());

    verify(repository, times(1)).findCommunesByVoivodeshipAndDistrictAndYear(anyString(), anyString(), any(Year.class));
  }

  @Test
  public void testVoivodeships() {
    TercRepository repository = mock(TercRepository.class);
    TercYearRepository tercYearRepository = mock(TercYearRepository.class);
    Year year = Year.of(2024);
    when(tercYearRepository.existsById(year)).thenReturn(true);

    TercEntity entity = new TercEntity();
    entity.setId(UUID.randomUUID());
    entity.setCode(new TercCode("0200000"));
    entity.setName("DOLNOŚLĄSKIE");
    entity.setType("województwo");
    entity.setYearFrom(year);

    when(repository.findVoivodeshipsByYear(year)).thenReturn(Set.of(entity));

    TercService tercService = new TercService(repository, tercYearRepository);
    Set<TercDetails> result = tercService.voivodeships(Optional.of(year));

    assertNotNull(result);
    assertEquals(1, result.size());
    verify(repository).findVoivodeshipsByYear(year);
  }

  @Test
  public void testGetByTercCode() {
    TercRepository repository = mock(TercRepository.class);
    TercYearRepository tercYearRepository = mock(TercYearRepository.class);
    Year year = Year.of(2024);
    TercCode tercCode = new TercCode("0201011");
    when(tercYearRepository.existsById(year)).thenReturn(true);

    TercEntity entity = new TercEntity();
    entity.setId(UUID.randomUUID());
    entity.setCode(tercCode);
    entity.setName("Bolesławiec");
    entity.setType("gmina miejska");
    entity.setYearFrom(year);

    when(repository.findByCodeAndYear(tercCode, year)).thenReturn(Optional.of(entity));

    TercService tercService = new TercService(repository, tercYearRepository);
    TercDetails result = tercService.getByTercCode(tercCode, Optional.of(year));

    assertNotNull(result);
    assertEquals("Bolesławiec", result.name());
    verify(repository).findByCodeAndYear(tercCode, year);
  }

  @Test
  public void testSearchRejectsInvalidPhraseLength() {
    TercRepository repository = mock(TercRepository.class);
    TercYearRepository tercYearRepository = mock(TercYearRepository.class);
    TercService tercService = new TercService(repository, tercYearRepository);

    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
        () -> tercService.search(Optional.empty(), Optional.empty(), PageRequest.of(0, 10)));
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
        () -> tercService.search(Optional.of("a"), Optional.empty(), PageRequest.of(0, 10)));
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
        () -> tercService.search(Optional.of(" "), Optional.empty(), PageRequest.of(0, 10)));
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
        () -> tercService.search(Optional.of("a".repeat(101)), Optional.empty(), PageRequest.of(0, 10)));
  }

}
