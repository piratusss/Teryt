package pl.apiraszewski.app.teryt.infrastructure.exception;

import java.util.UUID;

public class BorderImportException extends RollbackException {

  public BorderImportException(String message, Throwable throwable) {
    super(ErrorCode.BORDER_IMPORT_ERROR, message, throwable, UUID.randomUUID());
  }

  public BorderImportException(String message, UUID uuid) {
    super(ErrorCode.BORDER_IMPORT_ERROR, message, uuid);
  }
}
