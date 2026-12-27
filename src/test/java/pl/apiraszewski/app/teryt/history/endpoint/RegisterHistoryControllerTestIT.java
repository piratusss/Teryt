package pl.apiraszewski.app.teryt.history.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses voivodeship 99, which does not exist, so the register of the test database does not interfere. */
class RegisterHistoryControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void insertUnits() {
    // a village commune that became a town with a rural area
    terc("9901022", "Stara Wieś", "gmina wiejska", 2017, 2023);
    terc("9901023", "Stara Wieś", "gmina miejsko-wiejska", 2024, null);
    terc("9901024", "Stara Wieś", "miasto", 2024, null);
    // moved to another district
    terc("9901032", "Lipa", "gmina wiejska", 2017, 2023);
    terc("9902012", "Lipa", "gmina wiejska", 2024, null);
    // renamed
    terc("9901042", "Dąb", "gmina wiejska", 2017, 2023);
    terc("9901042", "Dąb Wielki", "gmina wiejska", 2024, null);
    // unchanged
    terc("9901052", "Sosna", "gmina wiejska", 2017, null);
  }

  @Test
  void linksRemovedCommuneToItsSuccessors() throws Exception {
    mockMvc.perform(get("/v1/history/terc/9901022")).andExpect(status().isOk())
        .andExpect(jsonPath("$.current").value(false))
        .andExpect(jsonPath("$.versions", hasSize(1)))
        .andExpect(jsonPath("$.versions[0].yearTo").value(2023))
        .andExpect(jsonPath("$.predecessors", empty()))
        .andExpect(jsonPath("$.successors[*].tercCode", contains("9901023", "9901024")))
        .andExpect(jsonPath("$.successors[0].certain").value(true));
  }

  @Test
  void linksNewCommuneToItsPredecessor() throws Exception {
    mockMvc.perform(get("/v1/history/terc/9901024")).andExpect(status().isOk())
        .andExpect(jsonPath("$.current").value(true))
        .andExpect(jsonPath("$.predecessors[*].tercCode", contains("9901022")))
        .andExpect(jsonPath("$.predecessors[0].year").value(2023))
        .andExpect(jsonPath("$.successors", empty()));
  }

  @Test
  void marksLinkByNameAsUncertain() throws Exception {
    mockMvc.perform(get("/v1/history/terc/9901032")).andExpect(status().isOk())
        .andExpect(jsonPath("$.successors[*].tercCode", contains("9902012")))
        .andExpect(jsonPath("$.successors[0].certain").value(false));
  }

  @Test
  void listsVersionsOfRenamedCommune() throws Exception {
    mockMvc.perform(get("/v1/history/terc/9901042")).andExpect(status().isOk())
        .andExpect(jsonPath("$.current").value(true))
        .andExpect(jsonPath("$.versions[*].name", contains("Dąb", "Dąb Wielki")))
        .andExpect(jsonPath("$.predecessors", empty()));
  }

  @Test
  void unknownCodeIsNotFound() throws Exception {
    mockMvc.perform(get("/v1/history/terc/9999999")).andExpect(status().isNotFound());
    mockMvc.perform(get("/v1/history/simc/9999999")).andExpect(status().isNotFound());
  }

  @Test
  void comparesTwoYears() throws Exception {
    mockMvc.perform(get("/v1/history/changes?from=2023&to=2024&voivodeship=99")).andExpect(status().isOk())
        .andExpect(header().string("X-Has-Next", "false"))
        .andExpect(jsonPath("$[*].code", contains("9901022", "9901023", "9901024", "9901032", "9901042", "9902012")))
        .andExpect(jsonPath("$[*].change", contains("REMOVED", "ADDED", "ADDED", "REMOVED", "RENAMED", "ADDED")))
        .andExpect(jsonPath("$[0].after").doesNotExist())
        .andExpect(jsonPath("$[1].before").doesNotExist())
        .andExpect(jsonPath("$[4].before.name").value("Dąb"))
        .andExpect(jsonPath("$[4].after.name").value("Dąb Wielki"));
    mockMvc.perform(get("/v1/history/changes?from=2024&to=2025&voivodeship=99")).andExpect(jsonPath("$", empty()));
  }

  @Test
  void filtersAndPagesChanges() throws Exception {
    mockMvc.perform(get("/v1/history/changes?from=2023&to=2024&voivodeship=99&type=ADDED&limit=2"))
        .andExpect(header().string("X-Has-Next", "true"))
        .andExpect(jsonPath("$[*].code", contains("9901023", "9901024")));
    mockMvc.perform(get("/v1/history/changes?from=2023&to=2024&voivodeship=99&type=ADDED&limit=2&page=1"))
        .andExpect(header().string("X-Has-Next", "false"))
        .andExpect(jsonPath("$[*].code", contains("9902012")));
  }

  @Test
  void showsLocalityAndStreetMovedToAnotherCommune() throws Exception {
    for (int year : new int[]{2023, 2024}) {
      jdbcTemplate.update("INSERT INTO simc_year (year) VALUES (?) ON CONFLICT DO NOTHING", year);
      jdbcTemplate.update("INSERT INTO ulic_year (year) VALUES (?) ON CONFLICT DO NOTHING", year);
      boolean old = year == 2023;
      String commune = old ? "02" : "03";
      jdbcTemplate.update("INSERT INTO simc (code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from, year_to) "
          + "VALUES (?, '99', '01', ?, '2', '01', '1', 'Osada', '9900001', '9900001', ?, ?)", "9901" + commune + "2", commune, old ? 2021 : 2024, old ? 2023 : null);
      jdbcTemplate.update("INSERT INTO ulic (code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from, year_to) "
          + "VALUES (?, '99', '01', ?, '2', '9900001', '99001', 'ul.', 'Maja', '3', ?, ?)", "9901" + commune + "2", commune, old ? 2021 : 2024, old ? 2023 : null);
    }

    mockMvc.perform(get("/v1/history/simc/9900001"))
        .andExpect(jsonPath("$.versions[*].tercCode", contains("9901022", "9901032")));
    mockMvc.perform(get("/v1/history/ulic/99001?simc=9900001"))
        .andExpect(jsonPath("$.versions[*].name", contains("3 Maja", "3 Maja")));
    for (String register : new String[]{"SIMC", "ULIC"}) {
      mockMvc.perform(get("/v1/history/changes?from=2023&to=2024&voivodeship=99&register=" + register))
          .andExpect(jsonPath("$[*].change", contains("MODIFIED")))
          .andExpect(jsonPath("$[0].after.tercCode").value("9901032"));
    }
  }

  @ParameterizedTest
  @CsvSource({
      "from=2024&to=2023, 400",
      "from=1990&to=2024, 404",
      "voivodeship=ab, 400",
      "register=ABC, 400",
      "type=ABC, 400"
  })
  void rejectsInvalidParameters(String query, int expected) throws Exception {
    mockMvc.perform(get("/v1/history/changes?" + query)).andExpect(status().is(expected));
  }

  private void terc(String code, String name, String type, int from, Integer to) {
    jdbcTemplate.update("INSERT INTO terc (code, voivodeship, district, community, category, name, type, year_from, year_to) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        code, code.substring(0, 2), code.substring(2, 4), code.substring(4, 6), code.substring(6), name, type, from, to);
  }
}
