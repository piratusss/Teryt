package pl.apiraszewski.app.teryt.common.model;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class ImportJobInfo {
    private UUID jobId;
    private String type; // SIMC, ULIC, TERC
    private ImportStatus status;
    private int totalRecords;
    private int processedRecords;
    private String message;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public enum ImportStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }
}
