package pl.apiraszewski.app.teryt.dataset.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * State of one data set served by the API.
 *
 * @param sourceDate date of the source file, {@code null} when unknown
 * @param years      years that can be queried, empty for data sets without history
 * @param records    current records, without historical ones
 * @param loadedAt   when the data was last loaded to this database
 */
public record DatasetInfo(
    String id,
    String name,
    String source,
    String sourceUrl,
    LocalDate sourceDate,
    List<Integer> years,
    long records,
    LocalDateTime loadedAt
) {
}
