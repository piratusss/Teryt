package pl.apiraszewski.app.teryt.sync.domain.model;

import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Result of the last check of an official source.
 *
 * @param availableDate   date of the file in the source
 * @param version         content of a register file, to be given when importing it; {@code null} for other data sets
 * @param updateAvailable {@code null} when it is not known, e.g. because the source did not respond
 * @param differences     number of records to change, only for registers
 * @param error           why the check failed
 */
public record SourceCheck(
    Dataset dataset,
    LocalDate availableDate,
    String version,
    Boolean updateAvailable,
    Integer differences,
    Boolean suspicious,
    String error,
    LocalDateTime checkedAt
) {
}
