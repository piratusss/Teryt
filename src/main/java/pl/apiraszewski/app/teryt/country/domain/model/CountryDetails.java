package pl.apiraszewski.app.teryt.country.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CountryDetails {

  private String code;
  private String alpha2;
  private String alpha3;
  private String englishName;
  private String polishName;
}
