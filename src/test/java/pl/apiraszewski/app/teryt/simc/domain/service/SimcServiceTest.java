package pl.apiraszewski.app.teryt.simc.domain.service;

import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntityPK;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;

import java.time.Year;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
public class SimcServiceTest  {

    @Mock
    private SimcRepository repository;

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
        simcEntity.setId(new SimcEntityPK("10","10", year.get()));
        Set<SimcEntity> expectedSimcEntities = new HashSet<>();
        expectedSimcEntities.add(simcEntity);

        Mockito.when(repository.findByCodeAndIdYear(code, year.get())).thenReturn(expectedSimcEntities);
        Mockito.when(repository.existsByIdYear(year.get())).thenReturn(true);

        // When
        Set<SimcDetails> resultCities = service.citiesByCodeAndYear(code, year, basic);

        // Then
        assertEquals(expectedSimcEntities.size(), resultCities.size(), "Number of cities should match");
        Mockito.verify(repository, Mockito.times(1)).findByCodeAndIdYear(code, year.get());
    }
}
