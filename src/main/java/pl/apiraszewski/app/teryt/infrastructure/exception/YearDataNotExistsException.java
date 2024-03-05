package pl.apiraszewski.app.teryt.infrastructure.exception;

import java.util.UUID;

public class YearDataNotExistsException extends RollbackException {

  public YearDataNotExistsException(String message, UUID uuid) {
    super(ErrorCode.YEAR_NOT_FOUND, message, uuid);
  }
}
