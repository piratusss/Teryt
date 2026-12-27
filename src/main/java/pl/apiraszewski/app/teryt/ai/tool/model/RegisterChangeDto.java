package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Difference of one register record between two years; {@code before} or {@code after} is missing for added and removed ones. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RegisterChangeDto(String change, String simcCode, String locality, String ulicCode, State before, State after) {

  public record State(String name, String kind, String tercCode, String commune) {
  }
}
