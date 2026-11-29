package pl.apiraszewski.app.teryt.search.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO response representing a single autocomplete suggestion.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutocompleteResponse {
  private String id;
  private String type;
  private String label;
  private String sublabel;
  private String tercCode;
  private String simcCode;
  private String ulicCode;
}
