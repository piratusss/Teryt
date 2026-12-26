package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo.ImportStatus;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.config.PrgImportProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.BuildingImportException;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BuildingImportJobServiceTest {

  private static final String FILE = "prg.zip";

  @TempDir
  private Path root;
  @Mock
  private BuildingImportService importService;
  private final ImportJobTracker jobTracker = new ImportJobTracker();
  private final List<Runnable> waiting = new ArrayList<>();
  private Path directory;

  @BeforeEach
  void createArchives() throws IOException {
    directory = Files.createDirectory(root.resolve("data"));
    writeArchive(directory.resolve(FILE));
    writeArchive(root.resolve("outside.zip"));
    lenient().when(importService.importVoivodeship(any(), any(), any())).thenAnswer(call ->
        new BuildingImportReport(call.getArgument(0), FILE, LocalDateTime.now(), 10, 1, 0, List.of()));
  }

  @Test
  void importsOnlyRequestedVoivodeships() {
    ImportJobInfo job = service(Runnable::run).start(FILE, Set.of("16"));

    verify(importService).importVoivodeship(eq("16"), eq(FILE), any());
    verify(importService, never()).importVoivodeship(eq("02"), any(), any());
    assertThat(status(job).getStatus()).isEqualTo(ImportStatus.COMPLETED);
    assertThat(status(job).getProcessedRecords()).isEqualTo(10);
  }

  @Test
  void importsAllWhenNoneRequested() {
    ImportJobInfo job = service(Runnable::run).start(FILE, Set.of());

    verify(importService).importVoivodeship(eq("02"), eq(FILE), any());
    verify(importService).importVoivodeship(eq("16"), eq(FILE), any());
    assertThat(status(job).getProcessedRecords()).isEqualTo(20);
  }

  @ParameterizedTest
  @ValueSource(strings = {"../outside.zip", "missing.zip", "", "."})
  void rejectsFileOutsideDirectory(String file) {
    assertThatThrownBy(() -> service(Runnable::run).start(file, Set.of())).isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(importService);
  }

  @Test
  void rejectsAbsolutePath() {
    String file = root.resolve("outside.zip").toAbsolutePath().toString();

    assertThatThrownBy(() -> service(Runnable::run).start(file, Set.of())).isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(importService);
  }

  @Test
  void rejectsFileThatIsNotAnArchive() throws IOException {
    Files.writeString(directory.resolve("text.zip"), "not a zip");

    assertThatThrownBy(() -> service(Runnable::run).start("text.zip", Set.of())).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsMissingVoivodeship() {
    assertThatThrownBy(() -> service(Runnable::run).start(FILE, Set.of("16", "99")))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("99");
    verifyNoInteractions(importService);
  }

  @Test
  void secondStartThrowsWhileRunning() {
    BuildingImportJobService service = service(waiting::add);
    service.start(FILE, Set.of());

    assertThatThrownBy(() -> service.start(FILE, Set.of())).isInstanceOf(ImportInProgressException.class);

    waiting.removeFirst().run();
    service.start(FILE, Set.of());
  }

  @Test
  void errorMarksJobAsFailed() {
    when(importService.importVoivodeship(any(), any(), any())).thenThrow(new OutOfMemoryError("heap"));

    ImportJobInfo[] job = new ImportJobInfo[1];
    assertThatThrownBy(() -> {
      BuildingImportJobService service = service(waiting::add);
      job[0] = service.start(FILE, Set.of());
      waiting.removeFirst().run();
    }).isInstanceOf(OutOfMemoryError.class);

    assertThat(status(job[0]).getStatus()).isEqualTo(ImportStatus.FAILED);
  }

  @Test
  void failureMessageListsFinishedVoivodeships() {
    when(importService.importVoivodeship(eq("16"), any(), any())).thenThrow(new BuildingImportException("damaged"));
    BuildingImportJobService service = service(Runnable::run);

    ImportJobInfo job = service.start(FILE, Set.of());

    assertThat(status(job).getStatus()).isEqualTo(ImportStatus.FAILED);
    assertThat(status(job).getMessage()).contains("damaged").contains("02");
    service.start(FILE, Set.of("02"));
  }

  @Test
  void releasesLockWhenTaskCannotBeScheduled() {
    boolean[] full = {true};
    BuildingImportJobService service = service(task -> {
      if (full[0]) {
        throw new RejectedExecutionException("queue is full");
      }
    });
    assertThatThrownBy(() -> service.start(FILE, Set.of())).isInstanceOf(RejectedExecutionException.class);

    full[0] = false;
    service.start(FILE, Set.of());
  }

  private BuildingImportJobService service(Executor executor) {
    PrgImportProperties properties = new PrgImportProperties();
    properties.setDirectory(directory);
    return new BuildingImportJobService(importService, jobTracker, properties, executor);
  }

  private ImportJobInfo status(ImportJobInfo job) {
    return jobTracker.getJob(job.getJobId()).orElseThrow();
  }

  private static void writeArchive(Path path) throws IOException {
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
      for (String name : List.of("16_opolskie_23.12.2026.gml", "02_dolnoslaskie_23.12.2026.gml", "readme.txt")) {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(name.getBytes());
        zip.closeEntry();
      }
    }
  }
}
