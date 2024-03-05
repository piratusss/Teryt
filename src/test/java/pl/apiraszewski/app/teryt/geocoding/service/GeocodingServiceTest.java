package pl.apiraszewski.app.teryt.geocoding.service;

import static org.mockito.Mockito.when;

import java.util.Collections;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimService;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;
import pl.apiraszewski.app.teryt.geocoding.domain.service.GeoCodingService;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;

import java.io.IOException;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class GeocodingServiceTest {

  private GeoCodingService geocodingService;
  @Mock
  private NominatimServiceInterface nominatimServiceInterface;

  @BeforeEach
  void setUp() {
    geocodingService = new GeoCodingService(nominatimServiceInterface);
  }

  @Test
   void testSearchAddress() {
    when(nominatimServiceInterface.search(ArgumentMatchers.any())).thenReturn(Collections.singletonList(new Address()));
    List<GeoLocalization> geoLocalization = geocodingService.searchLocalization("Królewska 1, Warszawa");
    Assertions.assertTrue(!geoLocalization.isEmpty());
  }

  @Test
   void testSearchAddressParams() {
    when(nominatimServiceInterface.search(ArgumentMatchers.any())).thenReturn(Collections.singletonList(new Address()));
    List<GeoLocalization> geoLocalization = geocodingService.searchLocalization("Królewska", "1", "00-060", "Warszawa");
    Assertions.assertTrue(!geoLocalization.isEmpty());
  }
}
