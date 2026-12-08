package pl.apiraszewski.app.teryt.terc.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.infrastructure.exception.AppExceptionHandler;
import pl.apiraszewski.app.teryt.infrastructure.exception.ReindexInProgressException;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.service.TercEmbeddingIndexer;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TercAdminControllerTest {

  private MockMvc mockMvc;

  @Mock
  private TercEmbeddingIndexer tercEmbeddingIndexer;

  @InjectMocks
  private TercAdminController controller;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setControllerAdvice(new AppExceptionHandler(new StaticMessageSource()))
        .build();
  }

  @Test
  void reindexShouldStartAsyncJobByDefaultAndReturnAccepted() throws Exception {
    UUID jobId = UUID.randomUUID();
    ImportJobInfo job = ImportJobInfo.builder()
        .jobId(jobId)
        .type(TercEmbeddingIndexer.JOB_TYPE)
        .status(ImportJobInfo.ImportStatus.PENDING)
        .startedAt(LocalDateTime.now())
        .message("Job initialized")
        .build();
    when(tercEmbeddingIndexer.startReindexAsync(eq(Optional.empty()))).thenReturn(job);

    mockMvc.perform(post("/api/admin/terc/reindex").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.jobId").value(jobId.toString()))
        .andExpect(jsonPath("$.type").value("TERC_EMBEDDING"))
        .andExpect(jsonPath("$.status").value("PENDING"));
  }

  @Test
  void reindexSyncShouldReturnOkWithDetailedReport() throws Exception {
    TercReindexResult report = new TercReindexResult(2024, 4215, 4215, 22, 12345L);
    when(tercEmbeddingIndexer.reindex(eq(Optional.of(Year.of(2024))))).thenReturn(report);

    mockMvc.perform(post("/api/admin/terc/reindex")
            .param("async", "false")
            .param("year", "2024")
            .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.year").value(2024))
        .andExpect(jsonPath("$.totalRecords").value(4215))
        .andExpect(jsonPath("$.indexedRecords").value(4215))
        .andExpect(jsonPath("$.batchesProcessed").value(22))
        .andExpect(jsonPath("$.durationMs").value(12345));
  }

  @Test
  void reindexShouldReturnConflictWhenAlreadyInProgress() throws Exception {
    when(tercEmbeddingIndexer.startReindexAsync(eq(Optional.empty())))
        .thenThrow(new ReindexInProgressException("TERC embedding reindexing is already in progress"));

    mockMvc.perform(post("/api/admin/terc/reindex").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value(409));
  }

  @Test
  void reindexShouldReturnNotFoundWhenYearMissing() throws Exception {
    when(tercEmbeddingIndexer.startReindexAsync(eq(Optional.of(Year.of(1990)))))
        .thenThrow(new YearDataNotExistsException("Not found data in TERC for year: 1990", UUID.randomUUID()));

    mockMvc.perform(post("/api/admin/terc/reindex").param("year", "1990").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());
  }

  @Test
  void getReindexStatusShouldReturnJobOrNotFound() throws Exception {
    UUID foundId = UUID.randomUUID();
    UUID missingId = UUID.randomUUID();
    ImportJobInfo job = ImportJobInfo.builder()
        .jobId(foundId)
        .type(TercEmbeddingIndexer.JOB_TYPE)
        .status(ImportJobInfo.ImportStatus.COMPLETED)
        .processedRecords(400)
        .totalRecords(400)
        .build();
    when(tercEmbeddingIndexer.getReindexStatus(foundId)).thenReturn(Optional.of(job));
    when(tercEmbeddingIndexer.getReindexStatus(missingId)).thenReturn(Optional.empty());

    mockMvc.perform(get("/api/admin/terc/reindex/status/{jobId}", foundId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.processedRecords").value(400));

    mockMvc.perform(get("/api/admin/terc/reindex/status/{jobId}", missingId))
        .andExpect(status().isNotFound());
  }
}
