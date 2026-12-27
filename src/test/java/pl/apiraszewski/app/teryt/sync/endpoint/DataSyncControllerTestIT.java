package pl.apiraszewski.app.teryt.sync.endpoint;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.infrastructure.exception.SourceUnavailableException;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterFile;
import pl.apiraszewski.app.teryt.sync.domain.service.SourceClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Imports run in their own transactions, so the tests undo their changes themselves. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DataSyncControllerTestIT extends BaseIT {

  private static final int YEAR = 2051;
  private static final LocalDate FILE_DATE = LocalDate.of(2051, 2, 3);
  private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private SourceClient sourceClient;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private CacheManager cacheManager;

  @BeforeEach
  @AfterEach
  void restoreData() {
    jdbcTemplate.update("DELETE FROM terc WHERE year_from = ?", YEAR);
    jdbcTemplate.update("UPDATE terc SET year_to = NULL WHERE year_to = ?", YEAR - 1);
    jdbcTemplate.update("DELETE FROM terc_year WHERE year = ?", YEAR);
    jdbcTemplate.update("DELETE FROM dataset_version WHERE dataset IN ('TERC', 'BORDER')");
    jdbcTemplate.update("DELETE FROM source_check");
    cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
  }

  @Test
  void showsDifferencesWithoutImporting() throws Exception {
    String csv = currentTerc().replace(";Bolesławiec;gmina miejska;", ";Nowa Nazwa;gmina miejska;") + "99;;;;TESTOWE;województwo;2051-01-01\n";

    mockMvc.perform(multipart("/api/admin/sync/TERC/diff").file(new MockMultipartFile("file", ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8))).with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fileYear").value(YEAR))
        .andExpect(jsonPath("$.added").value(1))
        .andExpect(jsonPath("$.changed").value(1))
        .andExpect(jsonPath("$.removed").value(0))
        .andExpect(jsonPath("$.suspicious").value(false))
        .andExpect(jsonPath("$.examples[?(@.kind == 'CHANGED')].current").value("Bolesławiec | gmina miejska"))
        .andExpect(jsonPath("$.examples[?(@.kind == 'ADDED')].key").value("99"));
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM terc WHERE year_from = ?", Integer.class, YEAR)).isZero();
  }

  @Test
  void rejectsBrokenFiles() throws Exception {
    for (String csv : new String[]{"WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n", "a;b\n1;2\n",
        "WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n02;01\n"}) {
      mockMvc.perform(multipart("/api/admin/sync/TERC/diff").file(new MockMultipartFile("file", csv.getBytes(StandardCharsets.UTF_8))).with(ADMIN))
          .andExpect(status().isBadRequest());
    }
  }

  @Test
  void checksAllSourcesAlsoWhenOneFails() throws Exception {
    jdbcTemplate.update("INSERT INTO dataset_version (dataset, source_date) VALUES ('BORDER', '2026-12-18')");
    when(sourceClient.findFileDate(anyString())).thenReturn(LocalDate.of(2026, 1, 1));
    when(sourceClient.findFileDate(contains("PRNG"))).thenReturn(FILE_DATE);
    publish(Register.TERC, currentTerc());
    when(sourceClient.downloadRegister(Register.SIMC)).thenThrow(new SourceUnavailableException("GUS is down"));
    when(sourceClient.downloadRegister(Register.ULIC)).thenThrow(new SourceUnavailableException("GUS is down"));

    mockMvc.perform(post("/api/admin/sync/check").with(ADMIN)).andExpect(status().isOk());

    mockMvc.perform(get("/api/admin/sync").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(6))
        .andExpect(jsonPath("$[?(@.dataset == 'BORDER')].updateAvailable").value(false))
        .andExpect(jsonPath("$[?(@.dataset == 'SIMC_GEOGRAPHY')].updateAvailable").value(true))
        .andExpect(jsonPath("$[?(@.dataset == 'TERC')].updateAvailable").value(false))
        .andExpect(jsonPath("$[?(@.dataset == 'SIMC')].error").value("GUS is down"));
  }

  @Test
  void importsCheckedVersionAndRemembersItsDate() throws Exception {
    publish(Register.TERC, currentTerc() + "99;;;;TESTOWE;województwo;2051-01-01\n");
    String version = readVersion();

    mockMvc.perform(post("/api/admin/sync/TERC/import").param("version", "0000000000000000").with(ADMIN)).andExpect(status().isConflict());
    String job = mockMvc.perform(post("/api/admin/sync/TERC/import").param("version", version).with(ADMIN))
        .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();

    String jobId = json(job).get("jobId").asString();
    await().atMost(Duration.ofSeconds(60)).untilAsserted(() ->
        mockMvc.perform(get("/api/admin/sync/status/" + jobId).with(ADMIN)).andExpect(jsonPath("$.status").value("COMPLETED")));
    assertThat(jdbcTemplate.queryForList("SELECT trim(code) FROM terc WHERE year_from = ?", String.class, YEAR)).containsExactly("99");
    assertThat(jdbcTemplate.queryForObject("SELECT source_date FROM dataset_version WHERE dataset = 'TERC'", LocalDate.class)).isEqualTo(FILE_DATE);
    mockMvc.perform(post("/api/admin/sync/TERC/import").param("version", version).with(ADMIN))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("up to date")));
  }

  @Test
  void blocksImportThatWouldRemoveManyRecords() throws Exception {
    String[] lines = currentTerc().split("\n");
    publish(Register.TERC, String.join("\n", java.util.Arrays.copyOf(lines, lines.length / 2)) + "\n");

    mockMvc.perform(post("/api/admin/sync/TERC/import").param("version", readVersion()).with(ADMIN))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message", containsString("force=true")));
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM terc WHERE year_to = ?", Integer.class, YEAR - 1)).isZero();
  }

  @Test
  void requiresAdministratorAndReportsUnavailableSource() throws Exception {
    when(sourceClient.downloadRegister(Register.TERC)).thenThrow(new SourceUnavailableException("GUS is down"));

    mockMvc.perform(get("/api/admin/sync")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/admin/sync/TERC/import").param("version", "x")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin/sync/TERC/diff").with(ADMIN)).andExpect(status().isBadGateway());
  }

  private String readVersion() throws Exception {
    return json(mockMvc.perform(get("/api/admin/sync/TERC/diff").with(ADMIN)).andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString()).get("version").asString();
  }

  private static JsonNode json(String content) {
    return JsonMapper.shared().readTree(content);
  }

  private void publish(Register register, String csv) {
    when(sourceClient.downloadRegister(register)).thenReturn(new RegisterFile(FILE_DATE, csv.getBytes(StandardCharsets.UTF_8)));
  }

  /** The register as GUS would publish it if nothing had changed. */
  private String currentTerc() {
    return jdbcTemplate.queryForList("SELECT concat_ws(';', voivodeship, coalesce(district, ''), coalesce(community, ''), "
            + "coalesce(category::text, ''), name, type, '2051-01-01') FROM terc WHERE year_to IS NULL ORDER BY code", String.class).stream()
        .collect(Collectors.joining("\n", "WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n", "\n"));
  }
}
