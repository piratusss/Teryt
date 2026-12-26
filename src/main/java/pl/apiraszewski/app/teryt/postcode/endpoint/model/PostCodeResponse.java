package pl.apiraszewski.app.teryt.postcode.endpoint.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PostCodeResponse {

    protected String postCode;

    protected String tercCode;

    protected String simcCode;

    protected String ulicCode;

    /** Year of the register the entry comes from. */
    protected Integer year;

}
