package pl.apiraszewski.app.teryt.search.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the SearchController class.
 */
class SearchControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Test()
  void testSearchPathWarszawa() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/search/details?phrase=warszawa")).
        andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).
        andReturn();
  }

  @Test()
  void testSearchPathWarszawaBasic() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/search/details?phrase=warszawa&basic=true")).
        andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).
        andReturn();
  }

  @Test()
  void testSearchPathLasekBasic() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/search/details?phrase=Lasek&basic=true")).
        andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).
        andReturn();
  }

  @Test()
  void testSearchPathLasekBasicCommunesLimit() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/search/details?phrase=Lasek&basic=true&communesLimit=true")).
        andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).
        andReturn();
  }

  @Test()
  void testSearchPathWarBasicCommunesLimit() throws Exception {
    MvcResult mvcResult = mockMvc.perform(get("/v1/search/details?phrase=War&basic=true&communesLimit=true")).
        andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).
        andReturn();
  }
}
