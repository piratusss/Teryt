package pl.apiraszewski.app.teryt.postcode.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsListResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeListResponse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostCodeControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Test()
  void testGetByPostCode() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/05-300")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(14, postCodeListResponse.getItems().size());
  }

  @Test()
  void testSearchByPostCode() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/search/05-300")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(14, postCodeListResponse.getItems().size());
  }

  @Test()
  void testSearchByPostCodeWildCard() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/search/05-30")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(45, postCodeListResponse.getItems().size());
  }

  @Test()
  void testGetByPostCodeWarsaw() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/00-059")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertNotNull(postCodeListResponse.getItems().get(0));
    Assertions.assertEquals("00-059", postCodeListResponse.getItems().get(0).getPostCode());
    Assertions.assertEquals("1465011", postCodeListResponse.getItems().get(0).getTercCode());
    Assertions.assertEquals("0918123", postCodeListResponse.getItems().get(0).getSimcCode());
    Assertions.assertEquals("19295", postCodeListResponse.getItems().get(0).getUlicCode());
  }

  @Test()
  void testGetByPostCodeWarsawDetails() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/00-059/details")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeDetailsListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeDetailsListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(1, postCodeListResponse.getItems().size());
    Assertions.assertNotNull(postCodeListResponse.getItems().get(0));
    Assertions.assertEquals("00-059", postCodeListResponse.getItems().get(0).getPostCode());
    Assertions.assertEquals("1465011", postCodeListResponse.getItems().get(0).getTercCode());
    Assertions.assertEquals("0918123", postCodeListResponse.getItems().get(0).getSimcCode());
    Assertions.assertEquals("19295", postCodeListResponse.getItems().get(0).getUlicCode());
    Assertions.assertEquals("Warszawa", postCodeListResponse.getItems().get(0).getTercName());
  }

  @Test()
  void testGetByPostCodeWithStreet() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/43-300?year=2021")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(90, postCodeListResponse.getItems().size());
  }

  @Test()
  void testGetByPostCodeDetails() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/05-311/details")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeDetailsListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeDetailsListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(10, postCodeListResponse.getItems().size());
  }

  @Test()
  void testGetByPostCodeDetailsWithStreet() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/43-300/details")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeDetailsListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeDetailsListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(90, postCodeListResponse.getItems().size());
  }

  @Test()
  void testGetByPostCodeDetailsWithStreetBoleslawiec() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/59-700/details")).andExpect(status().isOk()).andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeDetailsListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeDetailsListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertEquals(10, postCodeListResponse.getItems().size());
  }

  @Test
  void testGetByPostCodeNotFound() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/99-999"))
        .andExpect(status().isOk())
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertTrue(postCodeListResponse.getItems().isEmpty());
  }

  @Test
  void testGetByPostCodeDetailsNotFound() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/postcode/99-999/details"))
        .andExpect(status().isOk())
        .andReturn();
    String contentAsString = mvcResult.getResponse().getContentAsString();
    PostCodeDetailsListResponse postCodeListResponse = objectMapper.readValue(contentAsString, PostCodeDetailsListResponse.class);
    Assertions.assertNotNull(postCodeListResponse);
    Assertions.assertNotNull(postCodeListResponse.getItems());
    Assertions.assertTrue(postCodeListResponse.getItems().isEmpty());
  }

}
