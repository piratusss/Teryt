package pl.apiraszewski.app.teryt.verification.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import pl.apiraszewski.app.teryt.verification.domain.model.entity.BuildingExistsProjection;
import pl.apiraszewski.app.teryt.verification.endpoint.model.AddressVerificationResponse;

import java.util.Map;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AddressVerificationResponseMapper {

    default AddressVerificationResponse fromBuildingExistsProjection(BuildingExistsProjection buildingExistsProjection) {
        AddressVerificationResponse response = new AddressVerificationResponse();
        response.setHouseNo(buildingExistsProjection.getHouseNo());
        response.setExists(buildingExistsProjection.getExists());
        return response;
    }

    default AddressVerificationResponse toAddressVerificationResponseFromMapEntry(Map.Entry<String, Boolean> entry) {
        AddressVerificationResponse response = new AddressVerificationResponse();
        response.setHouseNo(entry.getKey());
        response.setExists(entry.getValue());
        return response;
    }

    pl.apiraszewski.app.teryt.verification.endpoint.model.AddressParseResponse toAddressParseResponse(pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult result);
}
