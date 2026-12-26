package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when a PRG address file is damaged or does not fit the loaded registers. The previous addresses stay unchanged.
 */
public class BuildingImportException extends RuntimeException {

  public BuildingImportException(String message) {
    super(message);
  }

  public BuildingImportException(String message, Throwable cause) {
    super(message, cause);
  }
}
