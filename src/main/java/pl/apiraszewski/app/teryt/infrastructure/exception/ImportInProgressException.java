package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when a PRG address import is requested while another one is still running.
 */
public class ImportInProgressException extends RuntimeException {

  public ImportInProgressException(String message) {
    super(message);
  }
}
