package pl.apiraszewski.app.teryt.terc.endpoint.model;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class TercWithPathResponse extends TercResponse {

    private String districtName;
    private String voivodeshipName;

}
