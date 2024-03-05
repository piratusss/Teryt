package pl.apiraszewski.app.teryt.border.endpoint.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.springframework.beans.factory.annotation.Autowired;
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

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
@Slf4j
public abstract class BorderResponseMapper {

  @Autowired
  private ObjectMapper objectMapper;
  @Autowired
  private TercService tercService;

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
    String wojId = byTercCode.code().voivodeshipPart().trim();
    String powId = byTercCode.code().districtPart().trim();
    String wojName = "";
    String powName = "";
    if (wojId != null && !wojId.isEmpty()) {
      TercDetails tercWoj = tercService.getByTercCode(new TercCode(wojId), Optional.empty());
      if (tercWoj != null) {
        wojName = tercWoj.name();
      }
    }
    if (powId != null && !powId.isEmpty()) {
      TercDetails tercPow = tercService.getByTercCode(new TercCode(wojId + powId), Optional.empty());
      if (tercPow != null) {
        powName = tercPow.name();
      }
    }

    borderResponse.setProperties(Map.of("tercCode", border.getTercCode().toString(),
        "tercName", byTercCode.name(), "tercVoiName", wojName, "tercDisName", powName));

    return borderResponse;
  }

}
