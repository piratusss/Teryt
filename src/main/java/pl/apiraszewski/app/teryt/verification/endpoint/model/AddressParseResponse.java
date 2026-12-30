package pl.apiraszewski.app.teryt.verification.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured response for parsed address components and verification outcome.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddressParseResponse {
  private String rawAddress;
  private String postalCode;
  private String cityName;
  private String simcCode;
  private String streetName;
  private String streetType;
  private String ulicCode;
  private String houseNumber;
  private String apartmentNumber;
  private String tercCode;
  private String voivodeship;
  private String district;
  private String commune;
  private Boolean buildingExists;
  private String status;
  /** Location of the building, only when {@code buildingExists} is true. */
  private Double latitude;
  private Double longitude;
  /** True when a typo was corrected: {@code cityName} and {@code streetName} then differ from the given text. */
  private boolean corrected;
}
