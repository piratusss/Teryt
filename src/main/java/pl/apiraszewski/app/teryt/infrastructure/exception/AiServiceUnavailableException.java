package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Controlled domain exception thrown when the Spatial AI LLM provider is temporarily unavailable
 * (e.g. circuit breaker open, upstream timeout, or provider failure without a healthy fallback).
 *
 * <p>Mapped centrally by {@link AppExceptionHandler} to HTTP {@code 503 Service Unavailable}
 * with a safe, user-facing message free of stack traces or upstream credentials.
 */
public class AiServiceUnavailableException extends RuntimeException {

  public static final String DEFAULT_SAFE_MESSAGE =
      "Usługa Spatial AI (model LLM) jest chwilowo niedostępna. "
          + "Spróbuj ponownie za chwilę lub podaj bezpośrednio 7-cyfrowy kod TERC.";

  public AiServiceUnavailableException() {
    super(DEFAULT_SAFE_MESSAGE);
  }

  public AiServiceUnavailableException(String message) {
    super(message != null && !message.isBlank() ? message : DEFAULT_SAFE_MESSAGE);
  }

  public AiServiceUnavailableException(String message, Throwable cause) {
    super(message != null && !message.isBlank() ? message : DEFAULT_SAFE_MESSAGE, cause);
  }
}
