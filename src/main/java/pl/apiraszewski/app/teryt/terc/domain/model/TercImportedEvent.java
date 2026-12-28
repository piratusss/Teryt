package pl.apiraszewski.app.teryt.terc.domain.model;

import java.time.Year;

/** Published when TERC data was imported; {@code year} is the newest imported year. */
public record TercImportedEvent(Year year) {
}
