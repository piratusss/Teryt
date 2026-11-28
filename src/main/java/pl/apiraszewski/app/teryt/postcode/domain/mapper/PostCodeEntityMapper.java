package pl.apiraszewski.app.teryt.postcode.domain.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.domain.model.entity.PostCodeProjection;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PostCodeEntityMapper {

    default PostCodeDetails toPostCodeDetails(PostCodeProjection postCodeProjection) {
        PostCodeDetails response = new PostCodeDetails();
        response.setPostCode(postCodeProjection.getPostCode());
        response.setTercCode(postCodeProjection.getTercCode());
        response.setSimcCode(postCodeProjection.getSimcCode());
        response.setUlicCode(postCodeProjection.getUlicCode());
        response.setYear(postCodeProjection.getYear());
        return response;
    }


}
