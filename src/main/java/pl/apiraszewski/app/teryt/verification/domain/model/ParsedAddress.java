package pl.apiraszewski.app.teryt.verification.domain.model;

import lombok.Builder;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.UlicDetails;

import java.util.List;

/**
 * Address components recognised in raw text.
 *
 * @param cityName  recognised locality name; set also when several localities share it and {@code city} is null
 * @param street    matched street, or null when unknown or ambiguous
 * @param ambiguous true when the text fits several localities or streets equally well
 * @param candidates same-named localities without a matched street that fit both the text and its postal code equally well,
 *                   empty when the text is not ambiguous in this way
 * @param unrecognisedWords true when no single street was found and some words are not a part of any other component, so the
 *                          text may name a street missing in the register
 */
@Builder
public record ParsedAddress(
    String postalCode,
    String cityName,
    SimcEntity city,
    UlicDetails street,
    String streetType,
    String houseNumber,
    String apartmentNumber,
    boolean ambiguous,
    boolean unrecognisedWords,
    List<SimcEntity> candidates
) {

  public ParsedAddress {
    candidates = candidates == null ? List.of() : List.copyOf(candidates);
  }
}
