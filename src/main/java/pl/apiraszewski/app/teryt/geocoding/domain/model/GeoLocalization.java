package pl.apiraszewski.app.teryt.geocoding.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class GeoLocalization {

    private Double longitude;
    private Double latitude;
}
