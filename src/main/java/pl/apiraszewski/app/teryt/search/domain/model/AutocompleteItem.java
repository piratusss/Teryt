package pl.apiraszewski.app.teryt.search.domain.model;

import lombok.Builder;

/**
 * Lightweight autocomplete suggestion item for typeahead / search bar components.
 */
@Builder
public record AutocompleteItem(
    String id,
    String type,
    String label,
    String sublabel,
    String tercCode,
    String simcCode,
    String ulicCode
) {
}
