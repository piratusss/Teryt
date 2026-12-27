package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/** ULIC street in one locality. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StreetDto(
    String ulicCode,
    String street,
    String city,
    String simcCode,
    String tercCode,
    String commune,
    String voivodeship
) {
}
