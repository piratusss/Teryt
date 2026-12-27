package pl.apiraszewski.app.teryt.sync.domain.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Objects;

/** CSV file of a register published by GUS. */
public record RegisterFile(LocalDate date, byte[] csv) {

  @Override
  public boolean equals(Object other) {
    return other instanceof RegisterFile file && Objects.equals(date, file.date) && Arrays.equals(csv, file.csv);
  }

  @Override
  public int hashCode() {
    return 31 * Objects.hashCode(date) + Arrays.hashCode(csv);
  }

  @Override
  public String toString() {
    return "RegisterFile[date=" + date + ", bytes=" + csv.length + "]";
  }
}
