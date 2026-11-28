package pl.apiraszewski.app.teryt.common.service;

import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo.ImportStatus;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ImportJobTracker {

    private final Map<UUID, ImportJobInfo> jobs = new ConcurrentHashMap<>();

    public ImportJobInfo createJob(String type) {
        cleanupOldJobs();
        UUID jobId = UUID.randomUUID();
        ImportJobInfo jobInfo = ImportJobInfo.builder()
                .jobId(jobId)
                .type(type)
                .status(ImportStatus.PENDING)
                .startedAt(LocalDateTime.now())
                .message("Job initialized")
                .build();
        jobs.put(jobId, jobInfo);
        return jobInfo;
    }

    private void cleanupOldJobs() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        jobs.entrySet().removeIf(entry -> {
            ImportJobInfo job = entry.getValue();
            return job.getCompletedAt() != null && job.getCompletedAt().isBefore(cutoff);
        });
        if (jobs.size() > 500) {
            jobs.entrySet().stream()
                .filter(e -> e.getValue().getStatus() == ImportStatus.COMPLETED || e.getValue().getStatus() == ImportStatus.FAILED)
                .sorted(java.util.Comparator.comparing(e -> e.getValue().getStartedAt()))
                .limit(jobs.size() - 500)
                .map(Map.Entry::getKey)
                .toList()
                .forEach(jobs::remove);
        }
    }

    public void updateProgress(UUID jobId, int processed, int total, String message) {
        ImportJobInfo job = jobs.get(jobId);
        if (job != null) {
            job.setStatus(ImportStatus.IN_PROGRESS);
            job.setProcessedRecords(processed);
            job.setTotalRecords(total);
            job.setMessage(message);
        }
    }

    public void completeJob(UUID jobId, int totalProcessed, String message) {
        ImportJobInfo job = jobs.get(jobId);
        if (job != null) {
            job.setStatus(ImportStatus.COMPLETED);
            job.setProcessedRecords(totalProcessed);
            job.setTotalRecords(totalProcessed);
            job.setMessage(message);
            job.setCompletedAt(LocalDateTime.now());
        }
    }

    public void failJob(UUID jobId, String errorMessage) {
        ImportJobInfo job = jobs.get(jobId);
        if (job != null) {
            job.setStatus(ImportStatus.FAILED);
            job.setMessage(errorMessage);
            job.setCompletedAt(LocalDateTime.now());
        }
    }

    public Optional<ImportJobInfo> getJob(UUID jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }
}
