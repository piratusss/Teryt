package pl.apiraszewski.app.teryt.ulic.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicYearRepository;

import java.time.Year;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class UlicServiceTest {

    @Test
    public void testVoivodeshipStreets() {
        // Given
        UlicRepository repository = Mockito.mock(UlicRepository.class);
        UlicYearRepository yearRepository = Mockito.mock(UlicYearRepository.class);
        UlicService service = new UlicService(repository, yearRepository);
        String voivodeshipId = "test-id";
        Year year = Year.now();

        UlicEntity ulicEntity = Mockito.mock(UlicEntity.class);
        Set<UlicEntity> ulicEntities = new HashSet<>();
        ulicEntities.add(ulicEntity);

        Mockito.when(ulicEntity.toUlicDetails()).thenReturn(new UlicDetails());
        Mockito.when(repository.findByVoivodeshipAndYear(Mockito.anyString(), Mockito.any())).thenReturn(ulicEntities);
        Mockito.when(yearRepository.existsById(year)).thenReturn(true);

        // When
        Set<UlicDetails> result = service.voivodeshipStreets(voivodeshipId, Optional.of(year));

        // Then
        Assertions.assertFalse(result.isEmpty());
        Assertions.assertEquals(result.size(), 1);
    }

    @Test
    public void testVoivodeshipStreets_NoData() {
        // Given
        UlicRepository repository = Mockito.mock(UlicRepository.class);
        UlicYearRepository yearRepository = Mockito.mock(UlicYearRepository.class);
        UlicService service = new UlicService(repository, yearRepository);
        String voivodeshipId = "non-existent-id";
        Year year = Year.now();

        Mockito.when(repository.findByVoivodeshipAndYear(Mockito.anyString(), Mockito.any())).thenReturn(Collections.emptySet());
        Mockito.when(yearRepository.existsById(year)).thenReturn(true);

        // When
        Set<UlicDetails> result = service.voivodeshipStreets(voivodeshipId, Optional.of(year));

        // Then
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    void testDistrictStreets() {
        UlicRepository repository = Mockito.mock(UlicRepository.class);
        UlicYearRepository yearRepository = Mockito.mock(UlicYearRepository.class);
        UlicService service = new UlicService(repository, yearRepository);

        String voivodeshipId = "TestVoivodeshipId";
        String districtId = "TestDistrictIdWithExtra";
        Optional<Year> year = Optional.empty();

        UlicEntity mockUlicEntity = mock(UlicEntity.class);
        UlicDetails mockUlicDetails = new UlicDetails();
        when(mockUlicEntity.toUlicDetails()).thenReturn(mockUlicDetails);

        Set<UlicEntity> expectedEntitySet = new HashSet<>();
        expectedEntitySet.add(mockUlicEntity);

        when(repository.findByVoivodeshipAndDistrictAndYear(voivodeshipId, districtId.substring(2), Year.now())).thenReturn(expectedEntitySet);
        when(yearRepository.existsById(Year.now())).thenReturn(true);

        Set<UlicDetails> resultUlicDetailsSet = service.districtStreets(voivodeshipId, districtId, year);

        Set<UlicDetails> expectedUlicDetailsSet = new HashSet<>();
        expectedUlicDetailsSet.add(mockUlicDetails);
        assertEquals(expectedUlicDetailsSet, resultUlicDetailsSet);
    }
}
