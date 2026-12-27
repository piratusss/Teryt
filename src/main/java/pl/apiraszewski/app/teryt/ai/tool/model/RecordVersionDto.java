package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/** State of a locality or street in a range of years; {@code toYear} is missing while it is current. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecordVersionDto(String simcCode, String ulicCode, String name, String kind, String tercCode, int fromYear, Integer toYear) {
}
