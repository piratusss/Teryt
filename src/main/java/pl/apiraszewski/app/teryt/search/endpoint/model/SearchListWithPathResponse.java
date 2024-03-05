package pl.apiraszewski.app.teryt.search.endpoint.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class SearchListWithPathResponse {

    private List<pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse> items;

}
