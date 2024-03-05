package pl.apiraszewski.app.teryt.geocoding.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class GeoLocalizationListResponse {
    private List<GeoLocalizationResponse> geoLocalizationList;
}
