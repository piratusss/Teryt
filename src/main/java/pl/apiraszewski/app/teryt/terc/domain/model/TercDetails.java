package pl.apiraszewski.app.teryt.terc.domain.model;

import lombok.Value;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;


public record TercDetails(TercCode code, String name, TercLevel level) {

}
