package pl.apiraszewski.app.teryt.terc.enpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import org.springframework.util.StringUtils;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse;
import pl.apiraszewski.app.teryt.terc.domain.model.CommuneDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.enpoint.model.TercDetailResponse;
import pl.apiraszewski.app.teryt.terc.enpoint.model.TercListResponse;
import pl.apiraszewski.app.teryt.terc.enpoint.model.TercResponse;
import pl.apiraszewski.app.teryt.terc.enpoint.model.TercWithPathResponse;
import pl.apiraszewski.app.teryt.terc.enpoint.model.CommuneDetailListResponse;
import pl.apiraszewski.app.teryt.terc.enpoint.model.CommuneDetailResponse;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TercMapper {

    TercMapper TERC_MAPPER = Mappers.getMapper(TercMapper.class);
    default TercResponse toTercResponse(TercDetails tercDetails) {
        TercResponse response = new TercResponse();
        response.setId(tercDetails.code().toString());
        response.setName(capitalizeIfNeeded(tercDetails.name()));
        response.setLevelName(capitalizeIfNeeded(tercDetails.level().getName()));
//        response.setLevelCode(tercDetails.getLevel().getCode().orElse(null));
        return response;
    }

    default TercWithPathResponse toTercWithPathResponse(TercDetails tercDetails) {
        TercWithPathResponse response = new TercWithPathResponse();
        response.setId(tercDetails.code().toString());
        response.setName(capitalizeIfNeeded(tercDetails.name()));
        response.setLevelName(capitalizeIfNeeded(tercDetails.level().getName()));
        return response;
    }

    default TercDetailResponse toTercDetailsResponse(TercDetails tercDetails) {
        TercDetailResponse response = new TercDetailResponse();
        response.setId(tercDetails.code().toString());
        response.setName(capitalizeIfNeeded(tercDetails.name()));
        response.setLevel(tercDetails.level());
        return response;
    }

    default TercListResponse mapTercDetailsToTercListResponse(Collection<TercDetails> tercDetails) {
        List<TercResponse> items = tercDetails.stream().map(this::toTercResponse).collect(Collectors.toList());
        TercListResponse response = new TercListResponse();
        response.setItems(items);
        return response;
    }

    private String capitalizeIfNeeded(String name) {
        if (allLettersUpperCase(name)) {
            return StringUtils.capitalize(name.toLowerCase());
        } else {
            return name;
        }
    }

    private boolean allLettersUpperCase(String name) {
        return name.chars().filter(Character::isAlphabetic).allMatch(Character::isUpperCase);
    }


    default CommuneDetailListResponse toCommuneDetailListResponse(List<CommuneDetails> terc) {

        if (terc == null) {
            return new CommuneDetailListResponse(new LinkedList<>());
        }
        List<CommuneDetailResponse> items = terc.stream().map(this::toCommuneDetailResponse).collect(Collectors.toList());
        CommuneDetailListResponse response = new CommuneDetailListResponse();
        response.setItems(items);
        return response;


    }

    default CommuneDetailResponse toCommuneDetailResponse(CommuneDetails communeDetails) {
        CommuneDetailResponse response = new CommuneDetailResponse();
        response.setId(communeDetails.getTercCode().code().toString());
        response.setName(capitalizeIfNeeded(communeDetails.getName()));
        response.setVoivodeship(capitalizeIfNeeded(communeDetails.getVoivodeship()));
        response.setCategory(communeDetails.getCategory());
        response.setDistrict(capitalizeIfNeeded(communeDetails.getDistrict()));
        return response;
    }

    List<TercDetailResponse> toTercDetailsResponse(Set<TercDetails> terc);

    default SearchResponse toSearchResponse(TercDetails tercDetails) {
        return SearchResponse.builder()
            .codeTerc(tercDetails.code().toString())
            .name(capitalizeIfNeeded(tercDetails.name()))
            .levelName(capitalizeIfNeeded(tercDetails.level().getName()))
            .source("TERC")
            .build();
    }

}
