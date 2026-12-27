package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Postal code, with the locality that it serves when the search was by code.
 *
 * @param streets names of streets, only when the code serves a single locality
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PostalCodeDto(
    String postalCode,
    String city,
    String simcCode,
    String tercCode,
    String commune,
    String voivodeship,
    Integer streetCount,
    List<String> streets,
    Integer year
) {
}
