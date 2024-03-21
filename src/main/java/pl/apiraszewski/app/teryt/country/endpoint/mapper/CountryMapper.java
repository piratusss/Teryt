package pl.apiraszewski.app.teryt.country.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.country.endpoint.model.CountryListResponse;
import pl.apiraszewski.app.teryt.country.endpoint.model.CountryResponse;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CountryMapper {

  CountryMapper COUNTRY_MAPPER = Mappers.getMapper(CountryMapper.class);

  default CountryResponse toCountryResponse(CountryDetails countryDetails) {
    return CountryResponse.builder()
        .code(countryDetails.getCode())
        .alpha2(countryDetails.getAlpha2())
        .alpha3(countryDetails.getAlpha3())
        .englishName(countryDetails.getEnglishName())
        .polishName(countryDetails.getPolishName())
        .build();
  }

  default CountryListResponse toCountryListResponse(Collection<CountryDetails> countryDetails) {
    List<CountryResponse> items = countryDetails.stream()
        .map(this::toCountryResponse)
        .collect(Collectors.toList());
    return CountryListResponse.builder()
        .items(items)
        .build();
  }
}
