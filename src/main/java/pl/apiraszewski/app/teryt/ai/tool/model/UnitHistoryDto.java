package pl.apiraszewski.app.teryt.ai.tool.model;

import java.util.List;

/** Changes of a TERC code and its population in chosen years. */
public record UnitHistoryDto(
    String tercCode,
    boolean current,
    List<Version> versions,
    List<Related> replacedUnits,
    List<Related> replacedBy,
    List<YearPopulation> populationByYear,
    Integer populationChange,
    Double populationChangePercent
) {

  public record Version(String name, String type, int fromYear, Integer toYear) {
  }

  public record Related(String tercCode, String name, String type, boolean certain) {
  }

  /** The name of field population is known to the output guardrail. */
  public record YearPopulation(int year, int population) {
  }
}
