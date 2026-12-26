package pl.apiraszewski.app.teryt.verification.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportJobService;

import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BuildingImportControllerTestIT extends BaseIT {

  private static final String URL = "/api/admin/buildings/import";
  private static final UserRequestPostProcessor ADMIN = user("admin").roles("ADMIN");

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private ImportJobTracker jobTracker;
  @MockitoBean
  private BuildingImportJobService jobService;

  @Test
  void requiresAdmin() throws Exception {
    mockMvc.perform(post(URL).param("file", "prg.zip")).andExpect(status().isUnauthorized());
    mockMvc.perform(get(URL + "/report")).andExpect(status().isUnauthorized());
    mockMvc.perform(post(URL).param("file", "prg.zip").with(user("user").roles("USER"))).andExpect(status().isForbidden());
  }

  @Test
  void startsJobAndReportsStatus() throws Exception {
    var job = jobTracker.createJob("BUILDINGS");
    when(jobService.start("prg.zip", Set.of("02", "16"))).thenReturn(job);

    mockMvc.perform(post(URL).param("file", "prg.zip").param("voivodeships", "16", "02").with(ADMIN))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.jobId").value(job.getJobId().toString()));
    mockMvc.perform(get(URL + "/status/" + job.getJobId()).with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("BUILDINGS"));
  }

  @Test
  void mapsErrors() throws Exception {
    when(jobService.start(any(), any())).thenThrow(new IllegalArgumentException("File not found"))
        .thenThrow(new ImportInProgressException("busy"));

    mockMvc.perform(post(URL).param("file", "../../etc/passwd").with(ADMIN)).andExpect(status().isBadRequest());
    mockMvc.perform(post(URL).param("file", "prg.zip").with(ADMIN)).andExpect(status().isConflict());
    mockMvc.perform(post(URL).with(ADMIN)).andExpect(status().isBadRequest());
    mockMvc.perform(get(URL + "/status/" + UUID.randomUUID()).with(ADMIN)).andExpect(status().isNotFound());
  }

  @Test
  void returnsReports() throws Exception {
    mockMvc.perform(get(URL + "/report").with(ADMIN)).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
  }
}
