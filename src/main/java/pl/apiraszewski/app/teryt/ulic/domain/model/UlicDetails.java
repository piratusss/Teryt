package pl.apiraszewski.app.teryt.ulic.domain.model;

import lombok.Value;
import org.apache.commons.lang3.StringUtils;

@Value
public class UlicDetails {

    private String code;
    private String sym;
    private String symUl;
    private String type;
    private String name_1;
    private String name_2;

    public String getFullName() {
        if (StringUtils.isNoneBlank(name_2)) {
            return type + " " + name_2 + " " + name_1;
        }
        return type + " " + name_1;


    }
}
