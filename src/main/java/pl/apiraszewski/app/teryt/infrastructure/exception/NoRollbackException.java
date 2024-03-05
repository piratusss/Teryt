package pl.apiraszewski.app.teryt.infrastructure.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

@Getter
@RequiredArgsConstructor
public class NoRollbackException extends RuntimeException {

  private final int code;
  private final String message;
  private final UUID uuid;
}
