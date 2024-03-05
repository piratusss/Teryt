package pl.apiraszewski.app.teryt.terc.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntityPK;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;

import java.time.Year;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
public class TercServiceTest {

  @Mock
  TercRepository repository;

  @InjectMocks
  TercService tercService;

  @Test
  public void testDistricts() {
    MockitoAnnotations.openMocks(this);

    TercCode tercCode = new TercCode("123456");
    Optional<Year> optionalYear = Optional.of(Year.now());

    // Create dummy data
    TercEntity tercEntity = new TercEntity();
    tercEntity.setType("województwo");
    tercEntity.setId(new TercEntityPK(tercCode, optionalYear.get()));
    Set<TercEntity> districtEntities = Stream.of(tercEntity).collect(Collectors.toSet());

    when(repository.findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(tercCode.voivodeshipPart(),
        optionalYear.get())).thenReturn(districtEntities);
    when(repository.existsByIdYear(optionalYear.get())).thenReturn(true);

    Set<TercDetails> districts = tercService.districts(tercCode, optionalYear);

    // assert that the districts are correctly retrieved
    assertEquals(districtEntities.stream().map(TercEntity::toTercDetails).collect(Collectors.toSet()), districts, "District data should match");

    // verify that the repository is called with correct arguments
    verify(repository).findByCommunityIsNullAndDistrictIsNotNullAndVoivodeshipAndIdYear(tercCode.voivodeshipPart(), optionalYear.get());
  }
}
