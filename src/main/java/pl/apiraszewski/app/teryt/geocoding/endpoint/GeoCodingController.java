package pl.apiraszewski.app.teryt.geocoding.endpoint;

import static pl.apiraszewski.app.teryt.geocoding.endpoint.mapper.GeoLocalizationMapper.GEO_LOCALIZATION_MAPPER;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.geocoding.domain.model.GeoLocalization;
import pl.apiraszewski.app.teryt.geocoding.domain.service.GeoCodingService;
import pl.apiraszewski.app.teryt.geocoding.endpoint.mapper.GeoLocalizationMapper;
import pl.apiraszewski.app.teryt.geocoding.endpoint.model.GeoLocalizationListResponse;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/geocoding")
public class GeoCodingController {

    private final GeoCodingService geoCodingService;

    @GetMapping("/general")
    public ResponseEntity<GeoLocalizationListResponse> getGeoLocalization(@RequestParam(value = "address", required = true) String address) throws IOException {

        List<GeoLocalization> geoLocalization = geoCodingService.searchLocalization(address);
        if (geoLocalization.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(new GeoLocalizationListResponse(GEO_LOCALIZATION_MAPPER.toGeoLocalizationResponse(geoLocalization)));
    }

    @GetMapping("")
    public ResponseEntity<GeoLocalizationListResponse> getGeoLocalizationAddress(@RequestParam(value = "street", required = false) String street, @RequestParam(value = "house_number", required = false) String houseNumber, @RequestParam(value = "post_code", required = false) String postCode, @RequestParam(value = "city", required = false) String city) throws IOException {

        List<GeoLocalization> geoLocalization = geoCodingService.searchLocalization(street, houseNumber, postCode, city);
        if (geoLocalization.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(new GeoLocalizationListResponse(GEO_LOCALIZATION_MAPPER.toGeoLocalizationResponse(geoLocalization)));
    }

    @GetMapping("/distance")
    public ResponseEntity<Double> getDistance(@RequestParam(value = "lat1", required = true) Double lat1, @RequestParam(value = "lon1", required = true) Double lon1, @RequestParam(value = "lat2", required = true) Double lat2, @RequestParam(value = "lon2", required = true) Double lon2) {

        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            ResponseEntity.badRequest().build();
        }
        Double distance = geoCodingService.distance(lat1, lon1, lat2, lon2);
        if (distance == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(distance);
    }
}
