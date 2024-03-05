package pl.apiraszewski.app.teryt.geocoding.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;
import pl.apiraszewski.app.teryt.geocoding.endpoint.model.GeoLocalizationResponse;

import java.util.List;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GeoLocalizationMapper {

    GeoLocalizationMapper GEO_LOCALIZATION_MAPPER = Mappers.getMapper(GeoLocalizationMapper.class);
    
    List<GeoLocalizationResponse> toGeoLocalizationResponse(List<GeoLocalization> geoLocalizations);
    GeoLocalizationResponse toGeoLocalizationResponse( GeoLocalization geoLocalizations);
}
