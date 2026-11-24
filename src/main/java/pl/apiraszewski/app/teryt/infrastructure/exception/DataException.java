package pl.apiraszewski.app.teryt.infrastructure.exception;

import java.util.UUID;

public class DataException extends RollbackException {

  public DataException(String message, Throwable throwable) {
    super(ErrorCode.DATA_ERROR, message, throwable, UUID.randomUUID());
  }

  public DataException(String message, UUID uuid) {
    super(ErrorCode.DATA_ERROR, message, uuid);
  }
}
