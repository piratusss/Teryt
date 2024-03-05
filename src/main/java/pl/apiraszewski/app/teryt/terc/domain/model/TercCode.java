package pl.apiraszewski.app.teryt.terc.domain.model;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;

import java.util.Objects;
import java.util.Optional;

public record TercCode(String code) implements Serializable {

  public TercCode(@NotNull String code) {
    Objects.requireNonNull(code);
    final String trimCode = code.trim();
    if (trimCode.length() < 2 || trimCode.length() > 7) {
      throw new IllegalArgumentException("Wrong code, allowed chars from 2 to 7");
    }
    if (!trimCode.chars().allMatch(Character::isDigit)) {
      throw new IllegalArgumentException("Wrong code, allowed only digits");
    }
    this.code = String.format("%-7s", trimCode);
  }

  public String voivodeshipPart() {
    return code.substring(0, 2);
  }

  public TercCode voivodeship() {
    return new TercCode(code.substring(0, 2));
  }

  public String districtPart() {
    return code.substring(2, 4);
  }

  public Optional<TercCode> district() {
    if (code.substring(2, 4).isBlank()) {
      return Optional.empty();
    }
    return Optional.of(new TercCode(code.substring(0, 4)));
  }

  public Optional<TercLevel> tercLevel() {
    if (code.substring(6, 7).isBlank()) {
      return Optional.empty();
    }
    return TercLevel.parseByCode(code.charAt(6) - '0');
  }

  @Override
  public String toString() {
    return code.trim();
  }
}
