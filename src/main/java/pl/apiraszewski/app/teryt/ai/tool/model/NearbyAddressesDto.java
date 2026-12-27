package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** Official addresses around a point, nearest first. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NearbyAddressesDto(String tercCode, String commune, String district, String voivodeship, String note, List<Address> addresses) {

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Address(String city, String street, String houseNumber, String postalCode, double distanceM) {
  }
}
