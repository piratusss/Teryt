package pl.apiraszewski.app.teryt.terc.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TercStatisticsControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void insertStatistics() {
    statistics("0201", 2026, 1_303_472_659L, 86_878);
    statistics("0201011", 2026, 22_853_662, 36_642);
    statistics("0201022", 2026, 289_132_120, 15_406);
    statistics("0201032", 2026, 267_749_218, 4_924);
    statistics("0201032", 2025, 1, 999_999);
    // a town that is a part of a commune is not a commune
    statistics("0201044", 2026, 16_100_242, 99_999);
  }

  @Test
  void ranksCommunesOfDistrict() throws Exception {
    mockMvc.perform(get("/v1/terc/ranking?within=0201&limit=2")).andExpect(status().isOk())
        .andExpect(jsonPath("$.year").value(2026))
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.units[*].tercCode", contains("0201011", "0201022")))
        .andExpect(jsonPath("$.units[*].position", contains(1, 2)))
        .andExpect(jsonPath("$.units[0].voivodeship").value("dolnośląskie"))
        .andExpect(jsonPath("$.units[0].populationPerKm2").value(1603.3));
    mockMvc.perform(get("/v1/terc/ranking?within=02&metric=AREA&limit=5"))
        .andExpect(jsonPath("$.units[*].tercCode", contains("0201022", "0201032", "0201011")));
    mockMvc.perform(get("/v1/terc/ranking?within=02&metric=DENSITY&descending=false&limit=1"))
        .andExpect(jsonPath("$.units[*].tercCode", contains("0201032")));
    mockMvc.perform(get("/v1/terc/ranking?level=DISTRICT")).andExpect(jsonPath("$.units[*].tercCode", contains("0201")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"level=ABC", "metric=ABC", "within=0201011", "within=020", "within=02&level=VOIVODESHIP", "within=x"})
  void rejectsInvalidRanking(String query) throws Exception {
    mockMvc.perform(get("/v1/terc/ranking?" + query)).andExpect(status().isBadRequest());
  }

  @Test
  void returnsPopulationByYear() throws Exception {
    jdbcTemplate.update("INSERT INTO terc_population (terc_code, year, population) VALUES ('0201011', 2025, 36000), ('0201011', 1995, 45000)");

    mockMvc.perform(get("/v1/terc/0201011/population")).andExpect(status().isOk())
        .andExpect(jsonPath("$.years[*].year", contains(1995, 2025)))
        .andExpect(jsonPath("$.change").value(-9000))
        .andExpect(jsonPath("$.changePercent").value(-20.0));
    mockMvc.perform(get("/v1/terc/0201022/population")).andExpect(status().isNotFound());
  }

  @Test
  void joinsPopulationOfCommuneThatChangedItsType() throws Exception {
    jdbcTemplate.update("INSERT INTO terc_population (terc_code, year, population) VALUES "
        + "('9901012', 2022, 100), ('9901013', 2023, 110), ('9901014', 2023, 40), ('9901015', 2023, 70)");

    mockMvc.perform(get("/v1/terc/9901013/population"))
        .andExpect(jsonPath("$.years[*].population", contains(100, 110)));
    mockMvc.perform(get("/v1/terc/9901014/population"))
        .andExpect(jsonPath("$.years[*].population", contains(40)));
  }

  @Test
  void returnsNutsUnits() throws Exception {
    jdbcTemplate.update("DELETE FROM terc_nuts");
    jdbcTemplate.update("INSERT INTO nuts (code, level, name) VALUES ('PL5', 1, 'A'), ('PL51', 2, 'B'), ('PL514', 3, 'C'), ('PL515', 3, 'D') "
        + "ON CONFLICT (code) DO UPDATE SET name = excluded.name");
    jdbcTemplate.update("INSERT INTO terc_nuts (district_code, nuts3) VALUES ('0201', 'PL515'), ('0264', 'PL514')");

    mockMvc.perform(get("/v1/terc/0201011/nuts")).andExpect(status().isOk())
        .andExpect(jsonPath("$.nuts1[0].code").value("PL5"))
        .andExpect(jsonPath("$.nuts2[0].name").value("B"))
        .andExpect(jsonPath("$.nuts3[*].code", contains("PL515")));
    mockMvc.perform(get("/v1/terc/02/nuts")).andExpect(jsonPath("$.nuts2", hasSize(1))).andExpect(jsonPath("$.nuts3", hasSize(2)));
    mockMvc.perform(get("/v1/terc/99/nuts")).andExpect(status().isNotFound());
  }

  private void statistics(String code, int year, long area, int population) {
    jdbcTemplate.update("INSERT INTO terc_statistics (terc_code, year, area_m2, population) VALUES (?, ?, ?, ?)", code, year, area, population);
  }
}
