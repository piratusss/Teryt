package pl.apiraszewski.app.teryt.verification.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HouseNumberTest {

  @ParameterizedTest
  @CsvSource({"12a,12A", "' 34 A ',34A", "10/12,10/12", "2-oficyna,2-OFICYNA", "5ł,5Ł"})
  void normalizes(String raw, String expected) {
    assertEquals(expected, HouseNumber.normalize(raw));
  }

  @Test
  void keepsMissingNumber() {
    assertNull(HouseNumber.normalize(null));
  }
}
