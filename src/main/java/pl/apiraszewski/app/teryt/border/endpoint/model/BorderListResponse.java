package pl.apiraszewski.app.teryt.border.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BorderListResponse {
    private final static String type = "FeatureCollection";

    private List<BorderResponse> features;
}
