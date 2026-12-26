package pl.apiraszewski.app.teryt.border.endpoint.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderResponse;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.endpoint.model.BorderListResponse;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@Slf4j
public class BorderResponseMapper {

  private final ObjectMapper objectMapper;
  private final TercService tercService;

  public BorderResponseMapper(ObjectMapper objectMapper, TercService tercService) {
    this.objectMapper = objectMapper;
    this.tercService = tercService;
  }

  public BorderListResponse mapBorderToBorderListResponse(Collection<Border> borders) {
    List<BorderResponse> items = borders.stream()
        .map(this::mapBorderToBorderListResponse)
        .toList();
    BorderListResponse response = new BorderListResponse();
    response.setFeatures(items);
    return response;
  }

  @SneakyThrows
  public BorderResponse mapBorderToBorderListResponse(Border border) {
    BorderResponse borderResponse = new BorderResponse();
    JsonNode sourceObject = objectMapper.readTree(border.getGeometry());
    // Plain Map: Spring MVC writes responses with Jackson 3, which serializes a Jackson 2 JsonNode as a bean
    borderResponse.setGeometry(objectMapper.convertValue(sourceObject, Map.class));
    TercDetails byTercCode = tercService.getByTercCode(border.getTercCode(), Optional.empty());
    String wojId = byTercCode != null ? byTercCode.code().voivodeshipPart().trim() : "";
    String powId = byTercCode != null ? byTercCode.code().districtPart().trim() : "";
    String wojName = "";
    String powName = "";
    if (!wojId.isEmpty()) {
      TercDetails tercWoj = tercService.getByTercCode(new TercCode(wojId), Optional.empty());
      if (tercWoj != null) {
        wojName = tercWoj.name();
      }
    }
    if (!powId.isEmpty()) {
      TercDetails tercPow = tercService.getByTercCode(new TercCode(wojId + powId), Optional.empty());
      if (tercPow != null) {
        powName = tercPow.name();
      }
    }

    java.util.Map<String, Object> properties = new java.util.HashMap<>();
    properties.put("tercCode", border.getTercCode().toString());
    properties.put("tercName", byTercCode != null ? byTercCode.name() : "");
    properties.put("tercVoiName", wojName);
    properties.put("tercDisName", powName);

    double[] bbox = computeBbox(sourceObject);
    if (bbox != null) {
      borderResponse.setBbox(bbox);
      java.util.Map<String, Double> centroid = new java.util.HashMap<>();
      centroid.put("lon", (bbox[0] + bbox[2]) / 2.0);
      centroid.put("lat", (bbox[1] + bbox[3]) / 2.0);
      properties.put("centroid", centroid);
    }

    borderResponse.setProperties(properties);

    return borderResponse;
  }

  private double[] computeBbox(JsonNode geometry) {
    if (geometry == null || !geometry.has("coordinates")) {
      return null;
    }
    double[] bounds = new double[]{Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
    boolean[] found = new boolean[]{false};
    traverseCoordinates(geometry.get("coordinates"), bounds, found);
    return found[0] ? bounds : null;
  }

  private void traverseCoordinates(JsonNode node, double[] bounds, boolean[] found) {
    if (node == null || !node.isArray()) {
      return;
    }
    if (node.size() >= 2 && node.get(0).isNumber() && node.get(1).isNumber()) {
      double lon = node.get(0).asDouble();
      double lat = node.get(1).asDouble();
      bounds[0] = Math.min(bounds[0], lon);
      bounds[1] = Math.min(bounds[1], lat);
      bounds[2] = Math.max(bounds[2], lon);
      bounds[3] = Math.max(bounds[3], lat);
      found[0] = true;
    } else {
      for (JsonNode child : node) {
        traverseCoordinates(child, bounds, found);
      }
    }
  }

}
