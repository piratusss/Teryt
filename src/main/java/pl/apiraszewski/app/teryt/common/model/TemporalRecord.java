package pl.apiraszewski.app.teryt.common.model;

import java.time.Year;
import java.util.UUID;

/**
 * Register record with a validity period; {@code yearTo} is null while the record is current.
 */
public interface TemporalRecord {

  UUID getId();

  void setYearTo(Year yearTo);
}
