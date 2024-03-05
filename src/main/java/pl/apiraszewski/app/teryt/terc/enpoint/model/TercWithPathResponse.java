package pl.apiraszewski.app.teryt.terc.enpoint.model;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class TercWithPathResponse extends TercResponse {

    private String districtName;
    private String voivodeshipName;

}
