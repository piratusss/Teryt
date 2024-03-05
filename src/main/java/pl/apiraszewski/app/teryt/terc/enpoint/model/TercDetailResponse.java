package pl.apiraszewski.app.teryt.terc.enpoint.model;

import lombok.Getter;
import lombok.Setter;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;


@Getter
@Setter
public class TercDetailResponse {

    private String id;
    private String name;
    private TercLevel level;

}
