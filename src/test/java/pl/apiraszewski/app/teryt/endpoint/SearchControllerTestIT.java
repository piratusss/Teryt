package pl.apiraszewski.app.teryt.search.endpoint;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.TerytApplication;

import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@SpringBootTest(
    webEnvironment = MOCK, //MOCK
    classes = TerytApplication.class)
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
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
