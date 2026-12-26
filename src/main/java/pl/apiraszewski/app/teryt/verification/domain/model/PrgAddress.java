package pl.apiraszewski.app.teryt.verification.domain.model;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Address point as published in PRG. Values are not corrected; empty elements are {@code null}.
 *
 * @param northing first coordinate in EPSG:2180
 * @param easting  second coordinate in EPSG:2180
 */
public record PrgAddress(
    UUID prgId,
    String simc,
    String placeName,
    String ulic,
    String streetName,
    String houseNumber,
    String postCode,
    Double northing,
    Double easting,
    LocalDate versionDate
) {
}
