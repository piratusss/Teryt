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
 * @param candidates equally good places that only the house number can tell apart: same-named localities that fit the
 *                   postal code, or same-named streets of one locality; empty when the text is not ambiguous in this way
 * @param unrecognisedWords true when some words are not a part of any component, so the text may name a street missing in
 *                          the register; with a street, only when the words suggest another locality
 * @param wrongPostalCode true when the postal code is in the register, but not for the commune of the locality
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
    boolean wrongPostalCode,
    List<Match> candidates
) {

  /** @param street null for an address without a street */
  public record Match(SimcEntity city, UlicDetails street) {
  }

  public ParsedAddress {
    candidates = candidates == null ? List.of() : List.copyOf(candidates);
  }
}
