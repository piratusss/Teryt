package pl.apiraszewski.app.teryt.history.domain.model;

/**
 * Change of one code between two years; {@code before} is null for added codes and {@code after} for removed ones.
 */
public record RegisterChange(ChangeType change, String code, String simc, State before, State after) {

  public record State(String tercCode, String name, String type) {
  }
}
