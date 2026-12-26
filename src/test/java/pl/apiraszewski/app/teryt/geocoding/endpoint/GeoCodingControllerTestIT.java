package pl.apiraszewski.app.teryt.geocoding.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.endpoint.model.GeoLocalizationListResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


class GeoCodingControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
   void testDistance() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/geocoding/distance?lat1=0&lat2=10&lon1=0&lon2=0")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    Double readValue = objectMapper.readValue(content, Double.class);
    Assertions.assertNotNull(readValue);
    Assertions.assertEquals(1111.8957696000016d, readValue);
  }

  @Test
  void distanceBetweenIdenticalPointsIsZero() throws Exception {
    for (double lat = 49.0; lat < 55.0; lat += 0.0613) {
      double lon = lat - 33.123;
      mockMvc.perform(get("/v1/geocoding/distance?lat1={lat}&lon1={lon}&lat2={lat}&lon2={lon}", lat, lon, lat, lon))
          .andExpect(status().isOk())
          .andExpect(result -> Assertions.assertEquals(0.0, Double.parseDouble(result.getResponse().getContentAsString()), 0.001));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "lat1=91&lon1=0&lat2=0&lon2=0", "lat1=0&lon1=0&lat2=-90.1&lon2=0", "lat1=0&lon1=181&lat2=0&lon2=0",
      "lat1=0&lon1=0&lat2=0&lon2=-180.5", "lat1=NaN&lon1=0&lat2=0&lon2=0", "lat1=&lon1=0&lat2=0&lon2=0", "lat1=52&lon1=21"
  })
  void distanceRejectsInvalidCoordinates(String query) throws Exception {
    mockMvc.perform(get("/v1/geocoding/distance?" + query)).andExpect(status().isBadRequest());
  }

  @Test
  void repeatedSearchDoesNotCallNominatimAgain() throws Exception {
    Mockito.when(nominatimService.search(any())).thenReturn(List.of(Address.builder().build()));

    for (int i = 0; i < 2; i++) {
      mockMvc.perform(get("/v1/geocoding/general?address=Pamiętana")).andExpect(status().isOk());
      mockMvc.perform(get("/v1/geocoding?city=Pamiętana&street=Leśna")).andExpect(status().isOk());
    }

    Mockito.verify(nominatimService, Mockito.times(2)).search(any());
  }

  @Test()
   void testFindAddressGeneral() throws Exception {
    Mockito.when(nominatimService.search(any())).thenReturn(List.of(Address.builder().build(), Address.builder().build()));
    MvcResult mvcResult = mockMvc.perform(get("/v1/geocoding/general?address=Warszawa")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    GeoLocalizationListResponse readValue = objectMapper.readValue(content, GeoLocalizationListResponse.class);
    Assertions.assertNotNull(readValue);
    Assertions.assertEquals(2, readValue.getGeoLocalizationList().size());
  }

  @Test()
   void testFindAddress() throws Exception {
    Mockito.when(nominatimService.search(any())).thenReturn(List.of(Address.builder().build(), Address.builder().build(), Address.builder().build()));
    MvcResult mvcResult = mockMvc.perform(get("/v1/geocoding?city=Warszawa&street=Królewska&house_number=1")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    GeoLocalizationListResponse readValue = objectMapper.readValue(content, GeoLocalizationListResponse.class);
    Assertions.assertNotNull(readValue);
    Assertions.assertEquals(3, readValue.getGeoLocalizationList().size());
  }
}
