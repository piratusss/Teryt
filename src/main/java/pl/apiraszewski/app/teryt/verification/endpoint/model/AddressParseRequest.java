package pl.apiraszewski.app.teryt.verification.endpoint.model;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for parsing a raw unstructured address string.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddressParseRequest {
  @Size(max = 500)
  private String rawAddress;
}
