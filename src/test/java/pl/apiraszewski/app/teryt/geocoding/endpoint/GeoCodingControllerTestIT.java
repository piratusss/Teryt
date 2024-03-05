package pl.apiraszewski.app.teryt.geocoding.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.TerytApplication;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.model.Address;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.service.NominatimServiceInterface;
import pl.apiraszewski.app.teryt.geocoding.endpoint.model.GeoLocalizationListResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@SpringBootTest(
    webEnvironment = MOCK, //MOCK
    classes = TerytApplication.class)
@AutoConfigureMockMvc
@Transactional
class GeoCodingControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @MockBean
  private NominatimServiceInterface nominatimService;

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

  @Test()
   void testFindAddressGeneral() throws Exception {
    Mockito.when(nominatimService.search(any())).thenReturn(List.of(new Address(), new Address()));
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
    Mockito.when(nominatimService.search(any())).thenReturn(List.of(new Address(), new Address(), new Address()));
    MvcResult mvcResult = mockMvc.perform(get("/v1/geocoding?city=Warszawa&street=Królewska&house_number=1")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    GeoLocalizationListResponse readValue = objectMapper.readValue(content, GeoLocalizationListResponse.class);
    Assertions.assertNotNull(readValue);
    Assertions.assertEquals(3, readValue.getGeoLocalizationList().size());
  }
}
