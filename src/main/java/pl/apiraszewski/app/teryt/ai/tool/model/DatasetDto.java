package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** Data set of the application. The name of field records is known to the output guardrail. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DatasetDto(String name, String source, String sourceDate, List<Integer> years, long records) {
}
