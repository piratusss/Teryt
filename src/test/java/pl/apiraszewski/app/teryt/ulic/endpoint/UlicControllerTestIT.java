package pl.apiraszewski.app.teryt.ulic.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


public class UlicControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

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
  public void streetsByTercCodeComeFromOneYear() throws Exception {
    for (String[] version : new String[][]{{"Dawna", "2015", "2020"}, {"Obecna", "2021", null}}) {
      jdbcTemplate.update("""
          INSERT INTO ulic (id, code, voivodeship, district, community, category, sym, sym_ul, type, name_1, year_from, year_to)
          VALUES (gen_random_uuid(), '9901011', '99', '01', '01', '1', '9000001', '90001', 'ul.', ?, ?::int, ?::int)
          """, version[0], version[1], version[2]);
    }

    jdbcTemplate.update("INSERT INTO ulic_year (year) VALUES (2020) ON CONFLICT DO NOTHING");

    mockMvc.perform(get("/v1/ulic/code/9901011"))
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(content().string(containsString("Obecna")));
    mockMvc.perform(get("/v1/ulic/code/9901011?year=2020"))
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(content().string(containsString("Dawna")));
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
