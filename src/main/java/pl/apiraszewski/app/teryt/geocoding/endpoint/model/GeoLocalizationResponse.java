package pl.apiraszewski.app.teryt.geocoding.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class GeoLocalizationResponse {

    private Double longitude;
    private Double latitude;
}
