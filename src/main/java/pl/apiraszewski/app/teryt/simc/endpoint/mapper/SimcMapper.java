package pl.apiraszewski.app.teryt.simc.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse;
import pl.apiraszewski.app.teryt.simc.domain.enums.SimcLevel;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcDetails;
import pl.apiraszewski.app.teryt.simc.domain.model.SimcLocality;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcListResponse;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcLocalityResponse;
import pl.apiraszewski.app.teryt.simc.endpoint.model.SimcResponse;

import java.util.Collection;
import java.util.stream.Collectors;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SimcMapper {

  SimcMapper SIMC_MAPPER = Mappers.getMapper(SimcMapper.class);

  default SimcResponse toSimcResponse(SimcDetails simcDetails) {
    return SimcResponse.builder()
        .name(simcDetails.name())
        .symbol(simcDetails.symbol())
        .tercCode(simcDetails.code()).build();
  }

  SimcLocalityResponse toSimcLocalityResponse(SimcLocality locality);

  default SimcListResponse toSimcListResponse(Collection<SimcDetails> simcDetails) {
    return SimcListResponse.builder().items(simcDetails.stream()
        .map(this::toSimcResponse)
        .collect(Collectors.toList())).build();
  }

  default SearchResponse toSearchResponse(SimcDetails simcDetails) {
    return SearchResponse.builder()
        .source("SIMC")
        .codeTerc(simcDetails.code())
        .codeSimcPod(simcDetails.symbolPod())
        .codeSimc(simcDetails.symbol())
        .name(simcDetails.name())
        .levelName(SimcLevel.parseByCode(Integer.valueOf(simcDetails.rm())).get().getName()).build();
  }
}
