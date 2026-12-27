package pl.apiraszewski.app.teryt.history.domain.model;

/**
 * State of a register record in a range of years.
 *
 * @param code     TERC code, SIMC symbol or ULIC symbol
 * @param simc     locality of a street, {@code null} in other registers
 * @param tercCode commune of a locality or street
 * @param yearFrom first year with this state among the imported years
 * @param yearTo   last year with this state, {@code null} while current
 */
public record RecordVersion(String code, String simc, String tercCode, String name, String type, int yearFrom, Integer yearTo) {
}
