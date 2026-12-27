package pl.apiraszewski.app.teryt.verification.domain.model;

/** Counts of verified rows: confirmed in PRG, missing there, and not checked. */
public record AddressBatchSummary(int rows, int confirmed, int missing, int unchecked) {

  @Override
  public String toString() {
    return "Rows: %d, confirmed: %d, not in PRG: %d, not checked: %d".formatted(rows, confirmed, missing, unchecked);
  }
}
