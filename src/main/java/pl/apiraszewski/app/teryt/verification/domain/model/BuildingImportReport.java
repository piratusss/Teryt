package pl.apiraszewski.app.teryt.verification.domain.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Result of the latest PRG address import of one voivodeship.
 *
 * @param unknownStreet loaded addresses whose street has no code in the ULIC register, so they cannot be confirmed
 * @param rejections rejected addresses, at most 1000; {@code rejected} holds their full number
 */
public record BuildingImportReport(
    String voivodeship,
    String sourceFile,
    LocalDateTime importedAt,
    int loaded,
    int rejected,
    int unknownStreet,
    List<Rejection> rejections
) {

  public record Rejection(UUID prgId, String reason, String simc, String place, String street, String houseNo) {
  }
}
