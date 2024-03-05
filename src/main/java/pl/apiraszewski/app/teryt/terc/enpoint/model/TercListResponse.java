package pl.apiraszewski.app.teryt.terc.enpoint.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class TercListResponse {

    private List<TercResponse> items;

}
