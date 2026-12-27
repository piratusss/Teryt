package pl.apiraszewski.app.teryt.ai.tool.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Records found in a register.
 *
 * @param total number of all matching records, {@code null} when unknown
 * @param note  what the model must tell or do, {@code null} when nothing special
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RegisterResultDto<T>(Long total, String note, List<T> items) {
}
