package pl.apiraszewski.app.teryt.postcode.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsListResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeDetailsResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeListResponse;
import pl.apiraszewski.app.teryt.postcode.endpoint.model.PostCodeResponse;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PostCodeMapper {

    PostCodeMapper POST_CODE_MAPPER = Mappers.getMapper(PostCodeMapper.class);

    default PostCodeResponse toPostCodeResponse(PostCodeDetails postCodeDetails) {
        PostCodeResponse response = new PostCodeResponse();
        response.setPostCode(postCodeDetails.getPostCode());
        response.setTercCode(postCodeDetails.getTercCode());
        response.setSimcCode(postCodeDetails.getSimcCode());
        response.setUlicCode(postCodeDetails.getUlicCode());
        return response;
    }

    default PostCodeListResponse mapPostCodeDetailsToSPostCodeListResponse(Collection<PostCodeDetails> postCodeDetails) {
        List<PostCodeResponse> items = postCodeDetails.stream().map(this::toPostCodeResponse).collect(Collectors.toList());
        PostCodeListResponse response = new PostCodeListResponse();
        response.setItems(items);

        return response;
    }


    default PostCodeDetailsListResponse mapPostCodeDetailsToSPostCodeDetailsListResponse(Collection<PostCodeDetails> postCodeDetails) {
        List<PostCodeDetailsResponse> items = postCodeDetails.stream().map(this::toPostCodeResponse).map(PostCodeDetailsResponse::new).collect(Collectors.toList());
        PostCodeDetailsListResponse response = new PostCodeDetailsListResponse();
        response.setItems(items);

        return response;
    }
}
