package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when an administrative reindex operation is requested while another reindex is already running.
 */
public class ReindexInProgressException extends RuntimeException {

  public ReindexInProgressException(String message) {
    super(message);
  }
}
