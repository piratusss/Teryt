package pl.apiraszewski.app.teryt.common.util;

import lombok.experimental.UtilityClass;
import pl.apiraszewski.app.teryt.common.MunicipalityType;


/**
 * Utility class containing methods for working with Teryt codes.
 */
@UtilityClass
public class TerytCodeUtil {

    public static int getVoivodeshipPart(String terytCode) {
        return Integer.parseInt(getVoivodeshipCode(terytCode));
    }

    public static String getVoivodeshipCode(String terytCode) {
        return terytCode.substring(0, 2);
    }

    public static String getCountyCode(String terytCode) {
        return terytCode.substring(0, 4);
    }

    public static int getCountyPart(String terytCode) {
        return Integer.parseInt(terytCode.substring(2, 4));
    }

    public static int getMunicipalityPart(String terytCode) {
        return Integer.parseInt(terytCode.substring(4, 6));
    }

    public static int getMunicipalityTypePart(String terytCode) {
        return Integer.parseInt(terytCode.substring(6));
    }

    public static MunicipalityType getMunicipalityType(String terytCode) {
        return MunicipalityType.getForCode(getMunicipalityTypePart(terytCode));
    }
}
