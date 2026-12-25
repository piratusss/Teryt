package pl.apiraszewski.app.teryt.simc.domain.service;

import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcYearRepository;

import java.time.Year;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
public class SimcServiceTest {

    @Mock
    private SimcRepository repository;

    @Mock
    private SimcYearRepository simcYearRepository;

    @InjectMocks
    private SimcService service;

    /**
     * Tests the citiesByCodeAndYear method in the SimcService class.
     */
    @Test
    public void testCitiesByCodeAndYear() {
        // Given
        String code = "0202";
        Optional<Year> year = Optional.of(Year.of(2020));
        boolean basic = true;

        SimcEntity simcEntity = new SimcEntity();
        simcEntity.setId(UUID.randomUUID());
        simcEntity.setCode(code);
        simcEntity.setSymbol("10");
        simcEntity.setSymbolPod("10");
        simcEntity.setYearFrom(year.get());
        simcEntity.setName("Wroclaw");
        Set<SimcEntity> expectedSimcEntities = new HashSet<>();
        expectedSimcEntities.add(simcEntity);

        Mockito.when(simcYearRepository.existsById(year.get())).thenReturn(true);
        Mockito.when(repository.findByCodeAndYear(code, year.get())).thenReturn(expectedSimcEntities);

        // When
        Set<SimcDetails> resultCities = service.citiesByCodeAndYear(code, year, basic);

        // Then
        assertEquals(expectedSimcEntities.size(), resultCities.size(), "Number of cities should match");
        Mockito.verify(repository, Mockito.times(1)).findByCodeAndYear(code, year.get());
    }

    @Test
    public void testSearchRejectsInvalidPhraseLength() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.search(Optional.empty(), Optional.empty(), false, PageRequest.of(0, 10)));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.search(Optional.of("a"), Optional.empty(), false, PageRequest.of(0, 10)));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.search(Optional.of(" "), Optional.empty(), false, PageRequest.of(0, 10)));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.search(Optional.of("a".repeat(101)), Optional.empty(), false, PageRequest.of(0, 10)));
    }
}
