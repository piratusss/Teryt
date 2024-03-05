package pl.apiraszewski.app.teryt.terc.domain.model.enums;

import lombok.AllArgsConstructor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@AllArgsConstructor
public enum TercLevel {
    VOIVODESHIP(null, "województwo"),
    CITY_AS_DISTRICT(null, "miasto na prawach powiatu"),
    CAPITAL_AS_DISTRICT(null, "miasto stołeczne, na prawach powiatu"),
    DISTRICT(null, "powiat"),
    COMMUNE_AS_CAPITAL(1, "gmina miejska, miasto stołeczne", true),
    COMMUNE_TOWN(1, "gmina miejska", true),
    COMMUNE_VILLAGE(2, "gmina wiejska", true),
    COMMUNE_TOWN_VILLAGE(3, "gmina miejsko-wiejska", true),
    CITY(4, "miasto"),
    VILLAGE_AREA(5, "obszar wiejski"),
    CITY_DISTRICT(8, "dzielnica"),
    CITY_DELEGATION(9, "delegatura");

    private Integer code;
    private String name;
    private boolean commune;

    TercLevel(Integer code, String name) {
        this(code, name, false);
    }

    private static final Map<Integer, TercLevel> ENUM_MAP_BY_CODE;
    private static final Map<String, TercLevel> ENUM_MAP_BY_NAME;

    static {
        ENUM_MAP_BY_CODE = new HashMap<>(TercLevel.values().length);
        ENUM_MAP_BY_NAME = new HashMap<>(TercLevel.values().length);
        for (TercLevel instance : TercLevel.values()) {
            if (instance.getCode().isPresent()) {
                ENUM_MAP_BY_CODE.put(instance.getCode().get(), instance);
            }
            ENUM_MAP_BY_NAME.put(instance.getName(), instance);
        }
    }

    public String getName() {
        return name;
    }

    public Optional<Integer> getCode() {
        return Optional.ofNullable(code);
    }

    public boolean isCommune() {
        return commune;
    }

    public static Optional<TercLevel> parseByCode(int code) {
        return Optional.ofNullable(ENUM_MAP_BY_CODE.get(code));
    }

    public static Optional<TercLevel> parseByName(String name) {
        return Optional.ofNullable(ENUM_MAP_BY_NAME.get(name));
    }

}
