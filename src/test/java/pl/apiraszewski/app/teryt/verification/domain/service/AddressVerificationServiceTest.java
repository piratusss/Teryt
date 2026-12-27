package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcService;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressVerificationRepository;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressVerificationServiceTest {

  @Mock
  private AddressVerificationRepository repository;

  @Mock
  private AddressParser addressParser;

  @Mock
  private pl.apiraszewski.app.teryt.terc.domain.service.TercService tercService;

  @Mock
  private SimcService simcService;

  @Mock
  private BuildingImportRepository buildingImportRepository;

  @Mock
  private pl.apiraszewski.app.teryt.verification.domain.model.repository.AddressLocationRepository locationRepository;

  @InjectMocks
  private AddressVerificationService service;

  @Test
  void testVerifyAddressExistsWithDuplicates() {
    SimcEntity place = new SimcEntity();
    place.setCode("0201011");
    place.setSymbol("0987654");
    place.setSymbolPod("0987654");
    when(simcService.findCurrentBySymbol("0987654")).thenReturn(Optional.of(place));
    when(simcService.cityOf(place)).thenReturn(place);
    when(buildingImportRepository.isImported("02")).thenReturn(true);
    when(repository.findOnStreet("0987654", "12345", Set.of("1", "2", "3"))).thenReturn(Set.of("1"));

    List<String> houseNumbersWithDuplicates = List.of("1", "2", "1", "3", "2");
    Map<String, Boolean> results = service.verifyAddressExists("0201011", "0987654", "12345", houseNumbersWithDuplicates);

    Assertions.assertNotNull(results);
    Assertions.assertEquals(3, results.size());
    Assertions.assertTrue(results.get("1"));
    Assertions.assertFalse(results.get("2"));
    Assertions.assertFalse(results.get("3"));
  }

  @Test
  void testParseAndVerifyAddressEmpty() {
    var result = service.parseAndVerifyAddress("");
    Assertions.assertEquals("EMPTY_INPUT", result.status());
  }

  @Test
  void testVerifyAddressExistsRejectsEmptyOrOversizedHouseNumbers() {
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> service.verifyAddressExists("0201011", "0987654", "12345", List.of()));

    List<String> tooMany = java.util.stream.IntStream.rangeClosed(1, 101)
        .mapToObj(String::valueOf)
        .toList();
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> service.verifyAddressExists("0201011", "0987654", "12345", tooMany));
  }

  @Test
  void testParseAndVerifyAddressRejectsOversizedInput() {
    String tooLong = "a".repeat(501);
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> service.parseAndVerifyAddress(tooLong));
  }
}
