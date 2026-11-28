package pl.apiraszewski.app.teryt.common.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo.ImportStatus;

import java.util.Optional;

class ImportJobTrackerTest {

  private ImportJobTracker tracker;

  @BeforeEach
  void setUp() {
    tracker = new ImportJobTracker();
  }

  @Test
  void testJobLifecycle() {
    ImportJobInfo job = tracker.createJob("SIMC");
    Assertions.assertNotNull(job);
    Assertions.assertNotNull(job.getJobId());
    Assertions.assertEquals("SIMC", job.getType());
    Assertions.assertEquals(ImportStatus.PENDING, job.getStatus());

    tracker.updateProgress(job.getJobId(), 50, 100, "In progress");
    Optional<ImportJobInfo> inProgress = tracker.getJob(job.getJobId());
    Assertions.assertTrue(inProgress.isPresent());
    Assertions.assertEquals(ImportStatus.IN_PROGRESS, inProgress.get().getStatus());
    Assertions.assertEquals(50, inProgress.get().getProcessedRecords());
    Assertions.assertEquals(100, inProgress.get().getTotalRecords());

    tracker.completeJob(job.getJobId(), 100, "Completed successfully");
    Optional<ImportJobInfo> completed = tracker.getJob(job.getJobId());
    Assertions.assertTrue(completed.isPresent());
    Assertions.assertEquals(ImportStatus.COMPLETED, completed.get().getStatus());
    Assertions.assertNotNull(completed.get().getCompletedAt());
  }

  @Test
  void testJobFailure() {
    ImportJobInfo job = tracker.createJob("ULIC");
    tracker.failJob(job.getJobId(), "CSV parse error");

    Optional<ImportJobInfo> failed = tracker.getJob(job.getJobId());
    Assertions.assertTrue(failed.isPresent());
    Assertions.assertEquals(ImportStatus.FAILED, failed.get().getStatus());
    Assertions.assertEquals("CSV parse error", failed.get().getMessage());
  }
}
