package pl.apiraszewski.app.teryt.ulic.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;

import java.time.Year;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class UlicServiceTest {

    @Test
    public void testVoivodeshipStreets() {
        // Given
        UlicRepository repository = Mockito.mock(UlicRepository.class);
        UlicService service = new UlicService(repository);
        String voivodeshipId = "test-id";
        Year year = Year.now();
        
        UlicEntity ulicEntity = Mockito.mock(UlicEntity.class);
        Set<UlicEntity> ulicEntities = new HashSet<>();
        ulicEntities.add(ulicEntity);
        
        Mockito.when(ulicEntity.toUlicDetails()).thenReturn(new UlicDetails());
        Mockito.when(repository.findByVoivodeshipAndIdYear(Mockito.anyString(), Mockito.any())).thenReturn(ulicEntities);
        Mockito.when(repository.existsByIdYear(year)).thenReturn(true);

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
        UlicService service = new UlicService(repository);
        String voivodeshipId = "non-existent-id";
        Year year = Year.now();
    
        Mockito.when(repository.findByVoivodeshipAndIdYear(Mockito.anyString(), Mockito.any())).thenReturn(Collections.emptySet());
        Mockito.when(repository.existsByIdYear(year)).thenReturn(true);
        // When
        Set<UlicDetails> result = service.voivodeshipStreets(voivodeshipId, Optional.of(year));
    
        // Then
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    void testDistrictStreets() {
        // Create a mock UlicRepository.
        UlicRepository repository = Mockito.mock(UlicRepository.class);
        // Create a UlicService instance with the mock repository.
        UlicService service = new UlicService(repository);

        String voivodeshipId = "TestVoivodeshipId";
        String districtId = "TestDistrictIdWithExtra";
        Optional<Year> year = Optional.empty();

        // Create a mock UlicEntity and set it to return a specific UlicDetails when called.
        UlicEntity mockUlicEntity = mock(UlicEntity.class);
        UlicDetails mockUlicDetails = new UlicDetails();
        when(mockUlicEntity.toUlicDetails()).thenReturn(mockUlicDetails);

        // Create a Set of UlicEntity and add the mock entity.
        Set<UlicEntity> expectedEntitySet = new HashSet<>();
        expectedEntitySet.add(mockUlicEntity);

        // Set up the repository to return the Set of entities when UlicRepository's findByVoivodeshipAndDistrictAndIdYear method is called.
        when(repository.findByVoivodeshipAndDistrictAndIdYear(voivodeshipId, districtId.substring(2), Year.now())).thenReturn(expectedEntitySet);
        when(repository.existsByIdYear(Year.now())).thenReturn(true);
        // Call districtStreets method.
        Set<UlicDetails> resultUlicDetailsSet = service.districtStreets(voivodeshipId, districtId, year);

        // The result should be a single-element Set containing the UlicDetails returned by the UlicEntity mock.
        Set<UlicDetails> expectedUlicDetailsSet = new HashSet<>();
        expectedUlicDetailsSet.add(mockUlicDetails);
        assertEquals(expectedUlicDetailsSet, resultUlicDetailsSet);
    }
}
