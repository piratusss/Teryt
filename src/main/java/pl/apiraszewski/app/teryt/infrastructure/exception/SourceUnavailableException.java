package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when an official source does not respond or returns something else than expected.
 */
public class SourceUnavailableException extends RuntimeException {

  public SourceUnavailableException(String message) {
    super(message);
  }

  public SourceUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
