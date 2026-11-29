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
    borderResponse.setGeometry(sourceObject);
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
    borderResponse.setProperties(properties);

    return borderResponse;
  }

}
