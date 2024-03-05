package pl.apiraszewski.app.teryt.simc.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Value;

/**
 * SimcDetails is a class that represents detailed information about a SIMC  entity. It provides the code, symbol, symbolPod, name, and rm of the entity.
 */

@Builder
public record SimcDetails(String code, String symbol, String symbolPod, String name, String rm) {

}
