package pl.apiraszewski.app.teryt.ulic.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


public class UlicControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Test()
  public void testStreetsByVoivodeship() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testStreetsByDistrict() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/district/01/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testStreetsByCommunity() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/voivodeship/02/district/01/communes/01/streets")).andExpect(status().isOk()).andReturn();
  }

  @Test()
  public void testtStreetsBySymbolByYea() throws Exception {

    MvcResult mvcResult = mockMvc.perform(get("/v1/ulic/0084468")).andExpect(status().isOk()).andReturn();
  }

  @Test
  public void testStreetsByTercCode() throws Exception {
    mockMvc.perform(get("/v1/ulic/code/0201011"))
        .andExpect(status().isOk());
  }

  @Test
  public void testStreetsByVoivodeshipWithYear() throws Exception {
    mockMvc.perform(get("/v1/ulic/voivodeship/02/streets?year=2021"))
        .andExpect(status().isOk());
  }

  @Test
  public void testStreetsBySymbolWithYear() throws Exception {
    mockMvc.perform(get("/v1/ulic/0084468?year=2021"))
        .andExpect(status().isOk());
  }

}
