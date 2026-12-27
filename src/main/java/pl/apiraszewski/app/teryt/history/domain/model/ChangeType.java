package pl.apiraszewski.app.teryt.history.domain.model;

/** Difference of one code between two years. */
public enum ChangeType {
  ADDED,
  REMOVED,
  RENAMED,
  /** The same name with another type, commune or parent locality. */
  MODIFIED
}
