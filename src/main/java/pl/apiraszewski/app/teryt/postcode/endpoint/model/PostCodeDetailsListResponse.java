package pl.apiraszewski.app.teryt.postcode.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PostCodeDetailsListResponse {

    private List<PostCodeDetailsResponse> items;
}
