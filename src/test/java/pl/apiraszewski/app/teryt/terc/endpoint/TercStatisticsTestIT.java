package pl.apiraszewski.app.teryt.terc.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TercStatisticsTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void returnsNewestStatistics() throws Exception {
    insert("0201011", 2025, 22_853_662, 40_000);
    insert("0201011", 2026, 22_853_662, 36_642);

    mockMvc.perform(get("/v1/terc/0201011/statistics")).andExpect(status().isOk())
        .andExpect(jsonPath("$.tercCode").value("0201011"))
        .andExpect(jsonPath("$.year").value(2026))
        .andExpect(jsonPath("$.areaKm2").value(22.85))
        .andExpect(jsonPath("$.population").value(36642))
        .andExpect(jsonPath("$.populationPerKm2").value(1603.3));
  }

  @Test
  void acceptsShortCodeAndMissingPopulation() throws Exception {
    insert("02", 2026, 19_947_019_130L, null);

    mockMvc.perform(get("/v1/terc/02/statistics")).andExpect(status().isOk())
        .andExpect(jsonPath("$.tercCode").value("02"))
        .andExpect(jsonPath("$.areaKm2").value(19947.02))
        .andExpect(jsonPath("$.population").doesNotExist())
        .andExpect(jsonPath("$.populationPerKm2").doesNotExist());
  }

  @Test
  void unitWithoutStatisticsIsNotFound() throws Exception {
    mockMvc.perform(get("/v1/terc/0201011/statistics")).andExpect(status().isNotFound());
  }

  @Test
  void rejectsInvalidCode() throws Exception {
    mockMvc.perform(get("/v1/terc/abc/statistics")).andExpect(status().isBadRequest());
  }

  private void insert(String code, int year, long area, Integer population) {
    jdbcTemplate.update("INSERT INTO terc_statistics (terc_code, year, area_m2, population) VALUES (?, ?, ?, ?)", code, year, area, population);
  }
}
