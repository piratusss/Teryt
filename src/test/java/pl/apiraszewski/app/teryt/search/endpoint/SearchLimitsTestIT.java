package pl.apiraszewski.app.teryt.search.endpoint;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Public searches must treat LIKE wildcards as ordinary characters and return a bounded page.
 */
class SearchLimitsTestIT extends BaseIT {

  private static final String HAS_NEXT = "X-Has-Next";

  @Autowired
  private MockMvc mockMvc;

  @ParameterizedTest
  @CsvSource({
      "/v1/search/details, %%", "/v1/search/details, __",
      "/v1/terc/search, %%", "/v1/terc/search, __",
      "/v1/terc/search/details, %%",
      "/v1/simc/search, %%", "/v1/simc/search, __",
      "/v1/simc/search?basic=true, %%"
  })
  void wildcardsInPhraseAreMatchedLiterally(String url, String phrase) throws Exception {
    MvcResult result = mockMvc.perform(get(url).param("phrase", phrase)).andExpect(status().isOk()).andReturn();

    assertThat(items(result)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"TERC", "SIMC", "ULIC"})
  void wildcardsInAutocompleteAreMatchedLiterally(String type) throws Exception {
    MvcResult result = mockMvc.perform(get("/v1/search/autocomplete").param("phrase", "%%").param("type", type))
        .andExpect(status().isOk()).andReturn();

    assertThat(JsonPath.<List<Object>>read(body(result), "$")).isEmpty();
  }

  @Test
  void wildcardsInPostCodeAreMatchedLiterally() throws Exception {
    MvcResult result = mockMvc.perform(get("/v1/postcode/search/__-___")).andExpect(status().isOk()).andReturn();

    assertThat(items(result)).isEmpty();
  }

  @Test
  void wildcardsInParentTercCodeAreMatchedLiterally() throws Exception {
    MvcResult result = mockMvc.perform(get("/v1/terc/communes/list").param("parentTercCode", "%"))
        .andExpect(status().isOk()).andReturn();

    assertThat(items(result)).isEmpty();
  }

  @Test
  void wildcardsInBorderCodeAreMatchedLiterally() throws Exception {
    mockMvc.perform(get("/v1/border/__/find")).andExpect(status().isNotFound());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/v1/terc/search?phrase=ow", "/v1/simc/search?phrase=ow", "/v1/simc/search?phrase=ow&basic=true",
      "/v1/terc/search/details?phrase=ow", "/v1/postcode/search/0"})
  void searchReturnsAtMost500ItemsByDefault(String url) throws Exception {
    MvcResult result = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn();

    assertThat(items(result)).hasSize(500);
    assertThat(result.getResponse().getHeader(HAS_NEXT)).isEqualTo("true");
  }

  @Test
  void combinedSearchLimitsEachRegister() throws Exception {
    MvcResult result = mockMvc.perform(get("/v1/search/details?phrase=ow&limit=5")).andExpect(status().isOk()).andReturn();

    assertThat(items(result)).hasSize(10);
    assertThat(result.getResponse().getHeader(HAS_NEXT)).isEqualTo("true");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/v1/terc/search?phrase=ow", "/v1/simc/search?phrase=ow", "/v1/terc/search/details?phrase=ow",
      "/v1/postcode/search/05-30?"})
  void consecutivePagesContinueTheSameOrder(String url) throws Exception {
    List<Object> joined = new ArrayList<>(items(mockMvc.perform(get(url + "&limit=5&page=0")).andReturn()));
    joined.addAll(items(mockMvc.perform(get(url + "&limit=5&page=1")).andReturn()));

    assertThat(joined).hasSize(10).doesNotHaveDuplicates()
        .isEqualTo(items(mockMvc.perform(get(url + "&limit=10")).andReturn()));
  }

  @Test
  void lastPageHasNoNext() throws Exception {
    MvcResult result = mockMvc.perform(get("/v1/terc/search?phrase=warszawa")).andExpect(status().isOk()).andReturn();

    assertThat(items(result)).hasSize(2);
    assertThat(result.getResponse().getHeader(HAS_NEXT)).isEqualTo("false");
  }

  @ParameterizedTest
  @ValueSource(strings = {"-1", "2147483647"})
  void pageOutOfRangeIsRejected(String page) throws Exception {
    mockMvc.perform(get("/v1/simc/search?phrase=ow").param("page", page)).andExpect(status().isBadRequest());
  }

  private static List<Object> items(MvcResult result) throws Exception {
    return JsonPath.read(body(result), "$.items");
  }

  private static String body(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }
}
