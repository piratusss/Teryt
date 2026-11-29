package pl.apiraszewski.app.teryt.verification.endpoint.model;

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
  private String rawAddress;
}
