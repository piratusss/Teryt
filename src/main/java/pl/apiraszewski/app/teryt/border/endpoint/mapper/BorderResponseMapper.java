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
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
    Map<String, String> names = findNames(borders);
    List<BorderResponse> items = borders.stream()
        .map(border -> toResponse(border, names))
        .toList();
    BorderListResponse response = new BorderListResponse();
    response.setFeatures(items);
    return response;
  }

  public BorderResponse mapBorderToBorderListResponse(Border border) {
    return toResponse(border, findNames(List.of(border)));
  }

  /** Names of the units and of their districts and voivodeships, read together because lists have hundreds of units. */
  private Map<String, String> findNames(Collection<Border> borders) {
    Set<TercCode> codes = borders.stream()
        .map(Border::getTercCode)
        .flatMap(code -> Stream.of(code, voivodeshipOf(code), districtOf(code)))
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    return tercService.getNamesByTercCodes(codes, Optional.empty());
  }

  private static TercCode voivodeshipOf(TercCode code) {
    return new TercCode(code.voivodeshipPart().trim());
  }

  private static TercCode districtOf(TercCode code) {
    String district = code.districtPart().trim();
    return district.isEmpty() ? null : new TercCode(code.voivodeshipPart().trim() + district);
  }

  @SneakyThrows
  private BorderResponse toResponse(Border border, Map<String, String> names) {
    BorderResponse borderResponse = new BorderResponse();
    JsonNode sourceObject = objectMapper.readTree(border.getGeometry());
    // Plain Map: Spring MVC writes responses with Jackson 3, which serializes a Jackson 2 JsonNode as a bean
    borderResponse.setGeometry(objectMapper.convertValue(sourceObject, Map.class));
    TercCode code = border.getTercCode();
    String name = names.get(code.toString());
    TercCode district = districtOf(code);

    Map<String, Object> properties = new HashMap<>();
    properties.put("tercCode", code.toString());
    properties.put("tercName", name != null ? name : "");
    properties.put("tercVoiName", name != null ? names.getOrDefault(voivodeshipOf(code).toString(), "") : "");
    properties.put("tercDisName", name != null && district != null ? names.getOrDefault(district.toString(), "") : "");

    double[] bbox = computeBbox(sourceObject);
    if (bbox != null) {
      borderResponse.setBbox(bbox);
      Map<String, Double> centroid = new HashMap<>();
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
