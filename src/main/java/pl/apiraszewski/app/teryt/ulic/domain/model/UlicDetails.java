package pl.apiraszewski.app.teryt.ulic.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;

@NoArgsConstructor
@Getter
@AllArgsConstructor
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

  /** Name without the street type, in the usual word order, e.g. "3 Maja" or "Adama Mickiewicza". */
  public String getStreetName() {
    return StringUtils.isNotBlank(name_2) ? name_2 + " " + name_1 : name_1;
  }
}
