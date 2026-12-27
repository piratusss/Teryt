package pl.apiraszewski.app.teryt.sync.domain.model;

import java.util.List;

/**
 * Differences between a register file and the data served now.
 *
 * @param version    identifies the content of the file; an import has to name the version that was checked
 * @param fileYear   year of the data in the file
 * @param suspicious true when more records differ than usually, e.g. because the file is incomplete
 * @param examples   some of the differences
 */
public record RegisterDiff(
    String register,
    String version,
    int fileYear,
    int currentRecords,
    int fileRecords,
    int added,
    int changed,
    int removed,
    double changedPercent,
    boolean suspicious,
    List<Difference> examples
) {

  public enum Kind {
    ADDED, CHANGED, REMOVED
  }

  /** Values are named by columns of the register, {@code null} when the record is missing on that side. */
  public record Difference(Kind kind, String key, String current, String incoming) {
  }

  public boolean hasDifferences() {
    return added + changed + removed > 0;
  }
}
