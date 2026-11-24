package pl.apiraszewski.app.teryt.terc.endpoint.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class TercListWithPathResponse {

    private List<TercWithPathResponse> items;

}
