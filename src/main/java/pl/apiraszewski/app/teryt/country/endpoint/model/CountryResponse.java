package pl.apiraszewski.app.teryt.country.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class CountryResponse {

  private String code;
  private String alpha2;
  private String alpha3;
  private String englishName;
  private String polishName;
}
