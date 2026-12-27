package pl.apiraszewski.app.teryt.dataset.endpoint;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DatasetControllerTestIT extends BaseIT {

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private CacheManager cacheManager;

  @BeforeEach
  @AfterEach
  void clearCache() {
    cacheManager.getCache(CacheConfig.CACHE_DATASETS).clear();
  }

  @Test
  void listsSourceDateYearsAndSize() throws Exception {
    jdbcTemplate.update("DELETE FROM dataset_version");
    jdbcTemplate.update("INSERT INTO dataset_version (dataset, source_date) VALUES ('BORDER', DATE '2026-12-18')");
    jdbcTemplate.update("INSERT INTO building_import (voivodeship, source_file, imported_at, loaded, rejected) "
        + "VALUES ('02', 'a.zip', TIMESTAMP '2026-12-26 10:00', 7, 0), ('04', 'a.zip', TIMESTAMP '2026-12-26 11:00', 5, 0)");

    mockMvc.perform(get("/v1/datasets")).andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id", contains("TERC", "SIMC", "ULIC", "BORDER", "BUILDINGS", "POST_CODE", "SIMC_GEOGRAPHY", "TERC_STATISTICS", "TERC_POPULATION", "NUTS")))
        .andExpect(jsonPath("$[0].years", hasItem(2026)))
        .andExpect(jsonPath("$[0].records", greaterThan(100)))
        .andExpect(jsonPath("$[0].sourceDate").doesNotExist())
        .andExpect(jsonPath("$[0].loadedAt").exists())
        .andExpect(jsonPath("$[3].sourceDate").value("2026-12-18"))
        .andExpect(jsonPath("$[3].years", empty()))
        .andExpect(jsonPath("$[4].records").value(12))
        .andExpect(jsonPath("$[4].loadedAt").value("2026-12-26T11:00:00"));
  }
}
