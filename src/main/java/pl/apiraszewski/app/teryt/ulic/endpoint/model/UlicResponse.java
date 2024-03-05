package pl.apiraszewski.app.teryt.ulic.endpoint.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UlicResponse {

    private String type;
    private String symUl;
    private String name1;
    private String name2;
    private String simcCode;
    private String tercCode;

}
