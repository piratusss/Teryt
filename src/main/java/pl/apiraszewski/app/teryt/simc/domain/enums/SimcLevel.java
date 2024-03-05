package pl.apiraszewski.app.teryt.simc.domain.enums;

import lombok.AllArgsConstructor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@AllArgsConstructor

public enum SimcLevel {
/*
*
    00 - część miejscowości
    01 - wieś
    02 - kolonia
    03 - przysiółek
    04 - osada
    05 - osada leśna
    06 - osiedle
    07 - schronisko turystyczne
    95 - dzielnica m. st. Warszawy
    96 - miasto
    98 - delegatura
    99 - część miasta

*
* */

    PART_OF_VILLAGE(0, "część miejscowości"),
    VILLAGE(1, "wieś"),
    COLOGNE(2, "kolonia"),
    HAMLET(3, "przysiółek"),
    SETTLEMENT(4, "osada"),
    FOREST_SETTLEMENT(5, "osada leśna"),
    ESTATE(6, "osiedle"),
    TOURIST_HOSTEL(7, "schronisko turystyczne"),
    DISTRICT(95, "dzielnica"),
    CITY(96, "miasto"),
    DELEGATION(98, "delegatura"),
    PART_OF_CITY(99, "część miasta");


    private Integer code;
    private String name;

    private static final Map<Integer, SimcLevel> ENUM_MAP_BY_CODE;
    private static final Map<String, SimcLevel> ENUM_MAP_BY_NAME;

    static {
        ENUM_MAP_BY_CODE = new HashMap<>(SimcLevel.values().length);
        ENUM_MAP_BY_NAME = new HashMap<>(SimcLevel.values().length);
        for (SimcLevel instance : SimcLevel.values()) {
            if (instance.getCode().isPresent()) {
                ENUM_MAP_BY_CODE.put(instance.getCode().get(), instance);
            }
            ENUM_MAP_BY_NAME.put(instance.getName(), instance);
        }
    }


    public static Optional<SimcLevel> parseByCode(int code) {
        return Optional.ofNullable(ENUM_MAP_BY_CODE.get(code));
    }

    public String getName() {
        return name;
    }

    public Optional<Integer> getCode() {
        return Optional.ofNullable(code);
    }
}
