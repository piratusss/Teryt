package pl.apiraszewski.app.teryt.infrastructure.exception;

import java.time.Year;
import java.util.Collection;

/**
 * Thrown when an import targets a year older than one already in the register. The delta logic only extends
 * history forwards, so such an import would leave overlapping validity periods.
 */
public class NewerYearImportedException extends RuntimeException {

  private NewerYearImportedException(String register, Year targetYear, Year newerYear) {
    super("Cannot import " + register + " data for year " + targetYear
        + ": newer year " + newerYear + " is already imported");
  }

  public static void throwIfAnyNewer(String register, Year targetYear, Collection<Year> importedYears) {
    importedYears.stream()
        .filter(year -> year.isAfter(targetYear))
        .max(Year::compareTo)
        .ifPresent(newerYear -> {
          throw new NewerYearImportedException(register, targetYear, newerYear);
        });
  }
}
