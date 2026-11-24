package pl.apiraszewski.app.teryt.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TerytCodeUtilTest {

  /**
   * This class tests the TerytCodeUtil utility, which is used for working with Teryt codes.
   * Specifically, it tests the getVoivodeshipPart method, which extracts the voivodeship part from a Teryt code.
   */

  @Test
  public void testGetVoivodeshipPartWithValidData() {
    String terytCode = "02030405";
    int expectedVoivodeshipPart = 2;

    int actualVoivodeshipPart = TerytCodeUtil.getVoivodeshipPart(terytCode);

    assertEquals(expectedVoivodeshipPart, actualVoivodeshipPart);
  }

  @Test
  public void testGetVoivodeshipPartWithEmptyString() {
    String terytCode = "";

    try {
      TerytCodeUtil.getVoivodeshipPart(terytCode);
    } catch (StringIndexOutOfBoundsException e) {
      assertEquals("Range [0, 2) out of bounds for length 0", e.getMessage());
    }
  }

  @Test
  public void testGetVoivodeshipPartWithInvalidData() {
    String terytCode = "ZZ0205";

    try {
      TerytCodeUtil.getVoivodeshipPart(terytCode);
    } catch (NumberFormatException e) {
      assertEquals("For input string: \"ZZ\"", e.getMessage());
    }
  }
  @Test
  public void testGetCountyCodeWithValidData() {
    String terytCode = "02030405";
    String expectedCountyCode = "0203";

    String actualCountyCode = TerytCodeUtil.getCountyCode(terytCode);

    assertEquals(expectedCountyCode, actualCountyCode);
  }

  @Test
  public void testGetCountyPartWithValidData() {
    String terytCode = "02030405";
    int expectedCountyPart = 3;

    int actualCountyPart = TerytCodeUtil.getCountyPart(terytCode);

    assertEquals(expectedCountyPart, actualCountyPart);
  }

  @Test
  public void testGetCountyPartWithEmptyString() {
    String terytCode = "";

    try {
      TerytCodeUtil.getCountyPart(terytCode);
    } catch (StringIndexOutOfBoundsException e) {
      assertEquals("Range [2, 4) out of bounds for length 0", e.getMessage());
    }
  }

  @Test
  public void testGetCountyPartWithInvalidData() {
    String terytCode = "02022405";

    try {
      TerytCodeUtil.getCountyPart(terytCode);
    } catch (NumberFormatException e) {
      assertEquals("For input string: \"02\"", e.getMessage());
    }
  }
  @Test
  public void testGetMunicipalityPartWithValidData() {
    String terytCode = "02030405";
    int expectedMunicipalityPart = 4;

    int actualMunicipalityPart = TerytCodeUtil.getMunicipalityPart(terytCode);

    assertEquals(expectedMunicipalityPart, actualMunicipalityPart);
  }

  @Test
  public void testGetMunicipalityTypePartWithValidData() {
    String terytCode = "02030405";
    int expectedMunicipalityTypePart = 5;

   int actualMunicipalityTypePart = TerytCodeUtil.getMunicipalityTypePart(terytCode);

   assertEquals(expectedMunicipalityTypePart, actualMunicipalityTypePart);
  }

  @Test
  public void testGetMunicipalityTypePartWithEmptyString() {
    String terytCode = "";

    try {
      TerytCodeUtil.getMunicipalityTypePart(terytCode);
    } catch (StringIndexOutOfBoundsException e) {
      assertEquals("Range [6, 0) out of bounds for length 0", e.getMessage());
    }
  }

  @Test
  public void testGetMunicipalityTypePartWithInvalidData() {
    String terytCode = "020304ZZ";

    try {
      TerytCodeUtil.getMunicipalityTypePart(terytCode);
    } catch (NumberFormatException e) {
      assertEquals("For input string: \"ZZ\"", e.getMessage());
    }
  }
}
