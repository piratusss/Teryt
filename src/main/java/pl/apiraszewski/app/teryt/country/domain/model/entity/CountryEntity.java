package pl.apiraszewski.app.teryt.country.domain.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity(name = "country")
@Getter
@Setter
@Table(name = "country")
public class CountryEntity {

  @Id
  private String code;
  @Column(name = "alpha2")
  private String alpha2;
  @Column(name = "alpha3")
  private String alpha3;
  @Column(name = "country_english")
  private String englishName;
  @Column(name = "country_polish")
  private String polishName;

  public CountryDetails toCountryDetails() {
    return new CountryDetails(code, alpha2, alpha3, englishName, polishName);
  }

}
