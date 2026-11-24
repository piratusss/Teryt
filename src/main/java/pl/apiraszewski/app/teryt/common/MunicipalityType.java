package pl.apiraszewski.app.teryt.common;

import java.util.Arrays;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import pl.apiraszewski.app.teryt.infrastructure.exception.DataException;

@Getter
@RequiredArgsConstructor
public enum MunicipalityType {
  URBAN_MUNICIPALITY(1, "gmina miejska"),
  RULAR_MUNICIPALITY(2, "gmina wiejska"),
  URBAN_RULAR_MUNICIPALITY(3, "gmina miejsko-wiejska"),
  TOWN_IN_URBAN_RULAR_MUNICIPALITY(4, "miasto w gminie miejsko-wiejskiej"),
  RULAR_AREA_IN_URBAN_RULAR_MUNICIPALITY(5, "obszar wiejski w gminie miejsko-wiejskiej"),
  WARSAW_DISTRICTS(8, "dzielnice m. st. Warszawy"),
  DELEGATIONS(9, "delegatury w miastach: Kraków, Łódź, Poznań i Wrocław");

  private final int code;
  private final String description;

  public static MunicipalityType getForCode(int code) {
    return Arrays.stream(MunicipalityType.values()).filter(value -> value.code == code)
        .findFirst()
        .orElseThrow(() -> new DataException("Invalid code: %s".formatted(code), UUID.randomUUID()));
  }

  public static boolean isValidCode(int codeToCheck) {
    return Arrays.stream(MunicipalityType.values()).map(MunicipalityType::getCode).anyMatch(code -> code == codeToCheck);
  }
}
