package pl.apiraszewski.app.teryt.sync.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;
import pl.apiraszewski.app.teryt.sync.domain.model.SourceCheck;

import java.time.LocalDate;
import java.util.List;

/**
 * Last checks of the sources.
 */
@Repository
@RequiredArgsConstructor
public class SourceCheckRepository {

  private final JdbcTemplate jdbcTemplate;

  public void save(SourceCheck check) {
    jdbcTemplate.update("""
        INSERT INTO source_check (dataset, available_date, version, update_available, differences, suspicious, error, checked_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (dataset) DO UPDATE SET available_date = excluded.available_date, version = excluded.version,
          update_available = excluded.update_available, differences = excluded.differences, suspicious = excluded.suspicious,
          error = excluded.error, checked_at = excluded.checked_at
        """, check.dataset().name(), check.availableDate(), check.version(), check.updateAvailable(), check.differences(),
        check.suspicious(), check.error(), check.checkedAt());
  }

  public List<SourceCheck> findAll() {
    return jdbcTemplate.query("SELECT * FROM source_check ORDER BY dataset", (row, index) -> new SourceCheck(
        Dataset.valueOf(row.getString("dataset")),
        row.getObject("available_date", LocalDate.class),
        row.getString("version"),
        row.getObject("update_available", Boolean.class),
        row.getObject("differences", Integer.class),
        row.getObject("suspicious", Boolean.class),
        row.getString("error"),
        row.getTimestamp("checked_at").toLocalDateTime()));
  }
}
