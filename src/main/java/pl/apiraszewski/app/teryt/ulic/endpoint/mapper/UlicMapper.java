package pl.apiraszewski.app.teryt.ulic.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import pl.apiraszewski.app.teryt.terc.endpoint.mapper.TercMapper;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicListResponse;
import pl.apiraszewski.app.teryt.ulic.endpoint.model.UlicResponse;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UlicMapper {

  UlicMapper TERC_MAPPER = Mappers.getMapper(UlicMapper.class);

  default UlicResponse toUlicResponse(UlicDetails ulicDetails) {
    UlicResponse response = new UlicResponse();
    response.setType(ulicDetails.getType());
    response.setName1(ulicDetails.getName_1());
    response.setName2(ulicDetails.getName_2());
    response.setSymUl(ulicDetails.getSymUl());
    response.setSimcCode(ulicDetails.getSym());
    response.setTercCode(ulicDetails.getCode());
    return response;
  }

  default UlicListResponse mapUlicDetailsToUlicListResponse(Collection<UlicDetails> ulicDetails) {
    List<UlicResponse> items = ulicDetails.stream()
        .map(this::toUlicResponse)
        .collect(Collectors.toList());
    UlicListResponse response = new UlicListResponse();
    response.setItems(items);
    return response;
  }

}
