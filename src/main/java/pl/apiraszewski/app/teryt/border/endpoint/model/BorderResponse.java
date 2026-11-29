package pl.apiraszewski.app.teryt.border.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class BorderResponse {
    private final  static  String type = "Feature";
    private Object geometry;
    private double[] bbox;
    private Map<String, Object> properties = new HashMap<>();

}
