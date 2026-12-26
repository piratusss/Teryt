package pl.apiraszewski.app.teryt.postcode.endpoint.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PostCodeDetailsResponse extends PostCodeResponse {

    private String simcName;
    private String tercName;
    private String ulicName;

    public PostCodeDetailsResponse(PostCodeResponse postCodeResponse) {
        this.postCode = postCodeResponse.getPostCode();
        this.simcCode = postCodeResponse.getSimcCode();
        this.tercCode = postCodeResponse.getTercCode();
        this.ulicCode = postCodeResponse.getUlicCode();
        this.year = postCodeResponse.getYear();
    }
}
