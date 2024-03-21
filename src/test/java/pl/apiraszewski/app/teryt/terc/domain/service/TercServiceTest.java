package pl.apiraszewski.app.teryt.terc.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Year;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheStore;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntityPK;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;

public class TercServiceTest {

  @Test
  public void testDistricts() {
    TercRepository repository = mock(TercRepository.class);
    TercCode tercCode = new TercCode("123456");
    Optional<Year> optionalYear = Optional.of(Year.now());
    CacheStore<Set<TercDetails>> voivodeshipsCache = mock(CacheStore.class);
    CacheStore<TercDetails> tercDetailsCache = mock(CacheStore.class);
    CacheStore<Year> yearCache = mock(CacheStore.class);
    TercService tercService = new TercService(repository, voivodeshipsCache, tercDetailsCache, yearCache);
    // Create dummy data
    TercEntity tercEntity = new TercEntity();
    tercEntity.setType("województwo");
    tercEntity.setId(new TercEntityPK(tercCode, optionalYear.get()));
    Set<TercEntity> districtEntities = Stream.of(tercEntity).collect(Collectors.toSet());

    when(repository.findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(tercCode.voivodeshipPart(),
        optionalYear.get())).thenReturn(districtEntities);

    when(repository.existsByIdYear(any(Year.class))).thenReturn(true);

    Set<TercDetails> districts = tercService.districts(tercCode, optionalYear);

    // assert that the districts are correctly retrieved
    assertEquals(districtEntities.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet()), districts, "District data should match");

    // verify that the repository is called with correct arguments
    verify(repository).findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(tercCode.voivodeshipPart(), optionalYear.get());
    verify(voivodeshipsCache, times(0)).get(anyString());
    verify(voivodeshipsCache, times(0)).add(anyString(), anySet());
    verify(tercDetailsCache, times(0)).get(anyString());
    verify(tercDetailsCache, times(0)).add(anyString(), any(TercDetails.class));
  }

  @Test
  public void communesShouldReturnCommunes() {
    final TercCode tercCode = new TercCode("123456");
    final Set<TercEntity> expectedEntities = Collections.singleton(mock(TercEntity.class));
    final TercDetails expectedDetails = mock(TercDetails.class);
    CacheStore<Set<TercDetails>> voivodeshipsCache = mock(CacheStore.class);
    CacheStore<TercDetails> tercDetailsCache = mock(CacheStore.class);
    CacheStore<Year> yearCache = mock(CacheStore.class);
    TercRepository repository = mock(TercRepository.class);
    when(expectedEntities.iterator().next().toTercDetails()).thenReturn(expectedDetails);
    when(repository.findByCommunityIsNotNullAndVoivodeshipAndDistrictAndIdYear(anyString(), anyString(), any(Year.class)))
        .thenReturn(expectedEntities);
    when(repository.existsByIdYear(any(Year.class))).thenReturn(true);
    TercService tercService = new TercService(repository, voivodeshipsCache, tercDetailsCache, yearCache);
    Set<TercDetails> tercDetails = tercService.communes(tercCode, Optional.empty(), false);

    assertEquals(1, tercDetails.size());
    assertEquals(expectedDetails, tercDetails.iterator().next());

    verify(repository, times(1)).findByCommunityIsNotNullAndVoivodeshipAndDistrictAndIdYear(anyString(), anyString(), any(Year.class));
    verify(voivodeshipsCache, times(0)).get(anyString());
    verify(voivodeshipsCache, times(0)).add(anyString(), anySet());
    verify(tercDetailsCache, times(0)).get(anyString());
    verify(tercDetailsCache, times(0)).add(anyString(), any(TercDetails.class));
  }

}
