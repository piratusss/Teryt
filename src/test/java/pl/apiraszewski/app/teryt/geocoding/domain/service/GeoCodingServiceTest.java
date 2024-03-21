package pl.apiraszewski.app.teryt.geocoding.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;

/**
 * This class contains tests for the GeoCodingService class.
 */
public class GeoCodingServiceTest {

  private NominatimServiceInterface nominatimServiceInterface;

  private GeoCodingService geoCodingService;

  @BeforeEach
  public void before() {
    nominatimServiceInterface = Mockito.mock(NominatimServiceInterface.class);
    geoCodingService = new GeoCodingService(nominatimServiceInterface);
  }

  private List<Address> createListOfAddresses(int size) {
    return IntStream.range(0, size)
        .mapToObj(i -> Address.builder().latitude(1).longitude(i).build())
        .collect(Collectors.toList());
  }

  @Test
  public void testSearchLocalizationWithSingleAddress() {
    String address = "address";
    when(nominatimServiceInterface.search(address)).thenReturn(createListOfAddresses(1));

    List<GeoLocalization> result = geoCodingService.searchLocalization(address);

    assertEquals(1, result.size());

    GeoLocalization geoLocalization = result.get(0);
    assertEquals(1, geoLocalization.getLatitude());
    assertEquals(0, geoLocalization.getLongitude());
  }

  @Test
  public void testSearchLocalizationWithMultipleAddresses() {
    String address = "address";
    when(nominatimServiceInterface.search(address)).thenReturn(createListOfAddresses(10));

    List<GeoLocalization> result = geoCodingService.searchLocalization(address);

    assertEquals(10, result.size());
    for (int i = 0; i < result.size(); i++) {
      GeoLocalization geoLocalization = result.get(i);
      assertEquals(1, geoLocalization.getLatitude());
      assertEquals(i , geoLocalization.getLongitude());
    }
  }

  @Test
  public void testSearchLocalizationWithDetailedAddress() {
    String street = "street";
    String houseNumber = "houseNumber";
    String postCode = "postCode";
    String city = "city";

    when(nominatimServiceInterface.search(geoCodingService.buildAddress(street, houseNumber, postCode, city)))
        .thenReturn(createListOfAddresses(1));

    List<GeoLocalization> result = geoCodingService.searchLocalization(street, houseNumber, postCode, city);
    assertEquals(1, result.size());

    GeoLocalization geoLocalization = result.get(0);
    assertEquals(1, geoLocalization.getLatitude());
    assertEquals(0, geoLocalization.getLongitude());
  }

  /**
   * Method: distance
   * <p>
   * This method tests the distance calculation method of the GeoCodingService class. It creates two sets of geographic coordinates and expects the distance
   * between them to be a certain value.
   *
   * @throws Exception if any error occurs
   */
  @Test
  public void testDistance() {
    NominatimServiceInterface nominatimServiceInterface = Mockito.mock(NominatimServiceInterface.class);
    GeoCodingService geoCodingService = new GeoCodingService(nominatimServiceInterface);

    double lat1 = 52.5200;
    double lon1 = 13.4050;
    double lat2 = 48.8566;
    double lon2 = 2.3522;

    double expectedDistance = 878; // Expected distance between Berlin (52.5200, 13.4050) and Paris (48.8566, 2.3522) in kilometers

    double actualDistance = geoCodingService.distance(lat1, lon1, lat2, lon2);

    assertEquals(expectedDistance, actualDistance, 1); // Delta allows for slight variations in the result (1 kilometer in this case)
  }

  @Test
  public void testReturnGeoLocalizationWhenAddressIsPassed(){
    Address addr = new Address();
    addr.setLatitude(45.0);
    addr.setLongitude(20.0);
    when(nominatimServiceInterface.search("Some address")).thenReturn(Arrays.asList(addr));

    assertEquals(Arrays.asList(new GeoLocalization(20.0, 45.0)),
        this.geoCodingService.searchLocalization("Some address"));
  }

  @Test
  public void testReturnEmptyWhenInvalidAddressIsPassed(){
    when(nominatimServiceInterface.search("Invalid address")).thenReturn(Arrays.asList());
    assertTrue(geoCodingService.searchLocalization("Invalid address").isEmpty());
  }

  @Test
  public void testReturnGeoLocalizationWhenFullAddressIsPassed() {
    Address addr = new Address();
    addr.setLatitude(45.0);
    addr.setLongitude(20.0);
    String fullAddress = geoCodingService.buildAddress("123 Manor St.", "305",
        "12345", "New York");
    when(nominatimServiceInterface.search(fullAddress)).thenReturn(Arrays.asList(addr));

    assertEquals(Arrays.asList(new GeoLocalization(20.0, 45.0)),
        geoCodingService.searchLocalization("123 Manor St.", "305", "12345", "New York"));
  }

  @Test
  public void testReturnEmptyWhenInvalidFullAddressIsPassed() {
    String invalidFullAddress = geoCodingService.buildAddress("Invalid street", "Invalid number",
        "Invalid post code", "Invalid city");
    when(nominatimServiceInterface.search(invalidFullAddress)).thenReturn(Arrays.asList());
    assertTrue(geoCodingService.searchLocalization("Invalid street", "Invalid number",
        "Invalid post code", "Invalid city").isEmpty());
  }
}
