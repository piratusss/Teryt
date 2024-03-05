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

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CountryMapper {

  CountryMapper COUNTRY_MAPPER = Mappers.getMapper(CountryMapper.class);

  default CountryResponse toCountryResponse(CountryDetails countryDetails) {
    CountryResponse response = new CountryResponse();
    response.setCode(countryDetails.getCode());
    response.setAlpha2(countryDetails.getAlpha2());
    response.setAlpha3(countryDetails.getAlpha3());
    response.setEnglishName(countryDetails.getEnglishName());
    response.setPolishName(countryDetails.getPolishName());
    return response;
  }

  default CountryListResponse toCountryListResponse(Collection<CountryDetails> countryDetails) {
    List<CountryResponse> items = countryDetails.stream().map(this::toCountryResponse).collect(Collectors.toList());
    CountryListResponse response = new CountryListResponse();
    response.setItems(items);
    return response;
  }

}
