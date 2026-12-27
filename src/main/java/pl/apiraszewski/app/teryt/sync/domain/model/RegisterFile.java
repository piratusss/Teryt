package pl.apiraszewski.app.teryt.sync.domain.model;

import java.time.LocalDate;

/** CSV file of a register published by GUS. */
public record RegisterFile(LocalDate date, byte[] csv) {
}
