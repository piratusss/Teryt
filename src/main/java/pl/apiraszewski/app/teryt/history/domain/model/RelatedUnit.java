package pl.apiraszewski.app.teryt.history.domain.model;

/**
 * Unit that took over from a removed one, or the other way round. TERYT does not publish such links, so they are derived.
 *
 * @param certain {@code true} for the same commune number with another type (a village commune that became a town),
 *                {@code false} when only the name and level match
 */
public record RelatedUnit(String tercCode, String name, String type, int year, boolean certain) {
}
