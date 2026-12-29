package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AddressTypoCorrectorTest {

  @ParameterizedTest(name = "{0} / {1}: {2}")
  @CsvSource({
      "ponla,      polna,      true",
      "poln,       polna,      true",
      "polnaa,     polna,      true",
      "pollna,     polna,      true",
      "polni,      polna,      true",
      "plna,       polna,      true",
      "gorra,      gora,       false",
      "polan,      polna,      true",
      "mickewicza, mickiewicza, true",
      "polna,      polna,      false",
      "dolna,      polna,      false",
      "polnica,    polna,      false",
      "plano,      polna,      false",
      "panlo,      polna,      false"
  })
  void recognisesOneMistake(String typed, String correct, boolean expected) {
    assertThat(AddressTypoCorrector.isTypo(typed, correct)).isEqualTo(expected);
  }
}
