package pl.apiraszewski.app.teryt.infrastructure.validation;

import static pl.apiraszewski.app.teryt.common.util.TerytCodeUtil.getCountyPart;
import static pl.apiraszewski.app.teryt.common.util.TerytCodeUtil.getMunicipalityPart;
import static pl.apiraszewski.app.teryt.common.util.TerytCodeUtil.getMunicipalityTypePart;
import static pl.apiraszewski.app.teryt.common.util.TerytCodeUtil.getVoivodeshipPart;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.apache.commons.lang3.StringUtils;
import pl.apiraszewski.app.teryt.common.MunicipalityType;
import pl.apiraszewski.app.teryt.infrastructure.validation.annotation.Teryt;

/**
 * The TerytValidation class is an implementation of the ConstraintValidator interface and is used to validate TERYT codes.
 */
public class TerytValidation implements ConstraintValidator<Teryt, String> {

  /**
   * Validates a TERYT code.
   *
   * @param code                        the TERYT code to be validated
   * @param constraintValidatorContext the constraint validator context
   * @return true if the TERYT code is valid, false otherwise
   */
  @Override
  public boolean isValid(final String code, ConstraintValidatorContext constraintValidatorContext) {
    if (StringUtils.isNumeric(code) && code.length() == 7) {
      return checkVoivodeship(getVoivodeshipPart(code))
          && checkCounty(getCountyPart(code))
          && checkMunicipality(getMunicipalityPart(code), getMunicipalityTypePart(code));
    }
    return false;
  }

  /**
   * Checks if the given voivodeship code is valid.
   *
   * @param code the voivodeship code to be checked
   * @return true if the voivodeship code is valid, false otherwise
   */
  private boolean checkVoivodeship(int code) {
    return isEven(code) && code >= 2 && code <= 98;
  }

  /**
   * Checks if the given county code is valid.
   *
   * @param code the county code to be checked
   * @return true if the county code is valid, false otherwise
   */
  private boolean checkCounty(int code) {
    return code >= 1 && code <= 99;
  }

  /**
   * Checks if the given municipality code and type are valid.
   *
   * @param municipalityCode the municipality code to be checked
   * @param municipalityType the municipality type to be checked
   * @return true if the municipality code and type are valid, false otherwise
   */
  private boolean checkMunicipality(int municipalityCode, int municipalityType) {
    return (municipalityCode >= 1 && municipalityCode <= 99) && MunicipalityType.isValidCode(municipalityType);
  }

  /**
   * Determines whether a given number is even.
   *
   * @param num the number to check
   * @return true if the number is even, false otherwise
   */
  private boolean isEven(int num) {
    return num % 2 == 0;
  }
}
