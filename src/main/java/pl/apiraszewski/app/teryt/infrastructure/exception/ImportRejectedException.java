package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when a file may not be imported without another look at it: it differs from the checked one or changes
 * suspiciously many records.
 */
public class ImportRejectedException extends RuntimeException {

  public ImportRejectedException(String message) {
    super(message);
  }
}
