package pl.apiraszewski.app.teryt.infrastructure.exception;

import lombok.Getter;

import java.util.UUID;

@Getter
public class RollbackException extends RuntimeException {

  private final int code;
  private final String message;
  private final UUID uuid;

  public RollbackException(int code, String message, UUID uuid) {
    super(message);
    this.code = code;
    this.message = message;
    this.uuid = uuid;
  }

  public RollbackException(int code, String message, Throwable throwable, UUID uuid) {
    super(message, throwable);
    this.code = code;
    this.message = message;
    this.uuid = uuid;
  }
}
