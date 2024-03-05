package pl.apiraszewski.app.teryt.ulic.endpoint.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UlicListResponse {

    List<UlicResponse> items;

}
