package pl.apiraszewski.app.teryt.country.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.TerytApplication;
import pl.apiraszewski.app.teryt.country.endpoint.model.CountryListResponse;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@SpringBootTest(
    webEnvironment = MOCK, //MOCK
    classes = TerytApplication.class)
@AutoConfigureMockMvc
@Transactional
class CountryControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
  void testGetAllCountries() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(249, postCodeListResponse.getItems().size());
  }

  @Test()
  void testSearchCountryPl() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries/search?phrase=Polska&lang=pl")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertEquals("Polska", postCodeListResponse.getItems().get(0).getPolishName());
  }

  @Test()
  void testSearchCountryEn() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/countries/search?phrase=Poland&lang=en")).
        andExpect(status().isOk()).
        andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    CountryListResponse postCodeListResponse = objectMapper.readValue(contentAsString, CountryListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertEquals("Polska", postCodeListResponse.getItems().get(0).getPolishName());
    Assertions.assertEquals("Poland", postCodeListResponse.getItems().get(0).getEnglishName());
  }
}
