package pl.apiraszewski.app.teryt.simc.endpoint.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Locality with its location (WGS 84) and inflection; both are null when PRNG does not have the locality.
 */
public record SimcLocalityResponse(
    String symbol,
    String name,
    String tercCode,
    Double latitude,
    Double longitude,
    @Schema(description = "Genitive as written in PRNG: a full word or an ending after a hyphen", example = "-mowa") String genitive,
    @Schema(example = "abramowski") String adjective
) {
}
