package pl.apiraszewski.app.teryt.infrastructure.exception;

/**
 * Thrown when user input violates AI safety guardrails (e.g. max length exceeded or prompt injection detected).
 */
public class PromptGuardrailException extends RuntimeException {

  public PromptGuardrailException(String message) {
    super(message);
  }
}
