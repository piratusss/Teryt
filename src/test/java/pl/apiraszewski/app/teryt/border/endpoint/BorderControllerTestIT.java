package pl.apiraszewski.app.teryt.border.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderResponse;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderListResponse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * This class is used to test the functionality of the BorderController class.
 * It performs integration tests for the API endpoints related to borders.
 */
class BorderControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  /**
   * This method is used to test the functionality of the `getBorder` endpoint.
   * It performs a GET request to "/v1/border/1815" using the `mockMvc` object.
   * It expects the response status to be "isOk".
   * It then retrieves the response content as a String and deserializes it into a `BorderResponse` object using the `objectMapper`.
   * Assertions are made to ensure that the `borderResponse` object and its properties are not null.
   *
   * @throws Exception if there is an error during the test
   */
  @Test()
  void testGetBorder() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/1815")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderResponse borderResponse = objectMapper.readValue(content, BorderResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getProperties());
    Assertions.assertNotNull(borderResponse.getGeometry());
  }

  @Test
  void borderGeometryShouldBeReturnedAsGeoJson() throws Exception {
    mockMvc.perform(get("/v1/border/1815"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.geometry.type").value("Polygon"))
        .andExpect(jsonPath("$.geometry.coordinates[0][0][0]").isNumber())
        .andExpect(jsonPath("$.geometry.coordinates[0][0][1]").isNumber())
        .andExpect(jsonPath("$.geometry.nodeType").doesNotExist());
  }

  @Test
  void borderListGeometryShouldBeReturnedAsGeoJson() throws Exception {
    mockMvc.perform(get("/v1/border/voivodeships/02/districts"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.features[0].geometry.type").isString())
        .andExpect(jsonPath("$.features[0].geometry.coordinates[0][0]").isArray());
  }

  @Test()
  void testGetVoivodeships() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/voivodeships")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertEquals(16, borderResponse.getFeatures().size());

  }

  @Test()
  void testGetVoivodeshipsCommunes() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/voivodeships/02/communes")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertEquals(168, borderResponse.getFeatures().size());

  }

  @Test()
  void testGetVoivodeshipsCommunesYear2021() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/voivodeships/02/communes?year=2021")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertEquals(169, borderResponse.getFeatures().size());

  }

  @Test()
  void testGetDistricts() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/voivodeships/02/districts")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertEquals(26, borderResponse.getFeatures().size());

  }

  @Test()
  void testGetCommunes() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/border/voivodeships/02/districts/0202/communes")).
        andExpect(status().isOk()).
        andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertEquals(7, borderResponse.getFeatures().size());

  }

  @Test
  void testGetFindBorder() throws Exception {
    mockMvc.perform(get("/v1/border/02/find"))
        .andExpect(status().isOk());
  }

  @Test
  void testGetFindBorderNotFound() throws Exception {
    mockMvc.perform(get("/v1/border/9999999/find"))
        .andExpect(status().isNotFound());
  }

  @Test
  void testLocateByCoordinates() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/border/locate?lat=51.1079&lon=17.0385"))
        .andExpect(status().isOk())
        .andReturn();
    String content = mvcResult.getResponse().getContentAsString();
    BorderListResponse borderResponse = objectMapper.readValue(content, BorderListResponse.class);
    Assertions.assertNotNull(borderResponse);
    Assertions.assertNotNull(borderResponse.getFeatures());
    Assertions.assertFalse(borderResponse.getFeatures().isEmpty());
  }

  @Test
  void returnsNotFoundForUnknownCode() throws Exception {
    mockMvc.perform(get("/v1/border/9999999")).andExpect(status().isNotFound());
    mockMvc.perform(get("/v1/border/9999999?simplify=0.005")).andExpect(status().isNotFound());
  }
}
