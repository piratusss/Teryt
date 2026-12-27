package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/** SIMC locality. The names of the code fields are known to the output guardrail. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalityDto(
    String simcCode,
    String name,
    String kind,
    String partOf,
    String tercCode,
    String commune,
    String district,
    String voivodeship,
    Double latitude,
    Double longitude
) {
}
