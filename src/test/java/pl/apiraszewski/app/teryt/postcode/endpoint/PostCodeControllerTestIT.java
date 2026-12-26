package pl.apiraszewski.app.teryt.postcode.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsListResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeListResponse;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostCodeControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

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

  @Test
  void returnsNewestYearOfEachPostCodeByDefault() throws Exception {
    insertPostCode("59-998", "0201052", 2021);
    insertPostCode("59-999", "0201052", 2021);
    insertPostCode("59-999", "0201011", 2026);

    mockMvc.perform(get("/v1/postcode/59-999")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].tercCode").value("0201011"))
        .andExpect(jsonPath("$.items[0].year").value(2026));
    // missing in 2026
    mockMvc.perform(get("/v1/postcode/59-998")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].year").value(2021));
    mockMvc.perform(get("/v1/postcode/search/59-99")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].postCode").value(contains("59-998", "59-999")))
        .andExpect(jsonPath("$.items[*].year").value(contains(2021, 2026)));
  }

  @Test
  void returnsOnlyRequestedYear() throws Exception {
    insertPostCode("59-998", "0201052", 2021);
    insertPostCode("59-999", "0201011", 2026);

    mockMvc.perform(get("/v1/postcode/59-998?year=2026")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(0));
    mockMvc.perform(get("/v1/postcode/search/59-99?year=2026")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].postCode").value(contains("59-999")));
  }

  @Test
  void detailsShowCodeOfCommuneMissingInRegister() throws Exception {
    insertPostCode("59-998", "0299011", 2021);

    mockMvc.perform(get("/v1/postcode/59-998/details")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].tercCode").value("0299011"))
        .andExpect(jsonPath("$.items[0].tercName").doesNotExist())
        .andExpect(jsonPath("$.items[0].year").value(2021));
  }

  /** Streets of Wrocław belong to its districts in ULIC, while post codes point to the city. */
  @Test
  void detailsNameStreetsOfCityWithDistricts() throws Exception {
    jdbcTemplate.update("""
        INSERT INTO ulic (code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from)
        VALUES ('0264029', '02', '64', '02', '9', '0986290', '99999', 'ul.', 'Testowa', 'Nowa', 2021)
        """);
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, ulic_code, year) VALUES ('59-998', '0264011', '0986283', '99999', 2021)");

    mockMvc.perform(get("/v1/postcode/59-998/details")).andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].simcName").value("Wrocław"))
        .andExpect(jsonPath("$.items[0].ulicName").value("ul. Nowa Testowa"));
  }

  private void insertPostCode(String postCode, String tercCode, int year) {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES (?, ?, '0191856', ?)",
        postCode, tercCode, year);
  }
}
