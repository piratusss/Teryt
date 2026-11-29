package pl.apiraszewski.app.teryt.search.endpoint.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import pl.apiraszewski.app.teryt.search.domain.model.AutocompleteItem;
import pl.apiraszewski.app.teryt.search.domain.model.SearchItem;
import pl.apiraszewski.app.teryt.search.endpoint.model.AutocompleteResponse;
import pl.apiraszewski.app.teryt.search.endpoint.model.SearchResponse;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SearchResponseMapper {

  SearchResponse toResponse(SearchItem item);

  List<SearchResponse> toResponseList(List<SearchItem> items);

  AutocompleteResponse toAutocompleteResponse(AutocompleteItem item);

  List<AutocompleteResponse> toAutocompleteResponseList(List<AutocompleteItem> items);
}
