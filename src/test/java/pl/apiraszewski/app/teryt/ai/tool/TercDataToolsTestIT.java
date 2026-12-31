package pl.apiraszewski.app.teryt.ai.tool;

import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.ai.domain.guardrail.TercOutputGuardrail;
import pl.apiraszewski.app.teryt.ai.domain.guardrail.ToolFacts;
import pl.apiraszewski.app.teryt.ai.tool.model.AddressCheckDto;
import pl.apiraszewski.app.teryt.ai.tool.model.UnitHistoryDto;
import pl.apiraszewski.app.teryt.ai.tool.model.UnitRankingDto;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportService;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TercDataToolsTestIT extends BaseIT {

  @Autowired
  private TercDataTools tools;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private BuildingImportService importService;

  @Test
  void ranksUnitsAndLimitsTheirNumber() {
    jdbcTemplate.update("INSERT INTO terc_statistics (terc_code, year, area_m2, population) VALUES "
        + "('0201011', 2026, 22853662, 36642), ('0201022', 2026, 289132120, 1866729)");

    UnitRankingDto ranking = tools.rankUnits("commune", "POPULATION", true, "02", 999);

    assertThat(ranking.units()).extracting(UnitRankingDto.Unit::tercCode).containsExactly("0201022", "0201011");
    assertThat(ranking.comparedUnits()).isEqualTo(2);
    assertThatThrownBy(() -> tools.rankUnits("miasto", "POPULATION", true, null, 5))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("COMMUNE");
  }

  @Test
  void showsHistoryWithPopulationOfSelectedYears() {
    jdbcTemplate.update("INSERT INTO terc (code, voivodeship, district, community, category, name, type, year_from, year_to) VALUES "
        + "('9901022', '99', '01', '02', '2', 'Wieś', 'gmina wiejska', 2017, 2023), ('9901023', '99', '01', '02', '3', 'Wieś', 'gmina miejsko-wiejska', 2024, NULL)");
    jdbcTemplate.update("INSERT INTO terc_population (terc_code, year, population) SELECT '9901022', y, y FROM generate_series(1998, 2023) y");
    jdbcTemplate.update("INSERT INTO terc_population (terc_code, year, population) VALUES ('9901023', 2024, 1000)");

    UnitHistoryDto history = tools.getUnitHistory("9901022");

    assertThat(history.current()).isFalse();
    assertThat(history.replacedBy()).extracting(UnitHistoryDto.Related::tercCode).containsExactly("9901023");
    assertThat(history.populationByYear()).extracting(UnitHistoryDto.YearPopulation::year).containsExactly(1998, 2000, 2005, 2010, 2015, 2020, 2024);
    assertThat(history.populationChange()).isEqualTo(-998);
    assertThatThrownBy(() -> tools.getUnitHistory("9999999")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void verifiesAddressAndTellsWhenItWasNotChecked() throws Exception {
    AddressCheckDto unchecked = tools.verifyAddress("ul. Polna 7a, 59-700 Bolesławiec");
    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());
    AddressCheckDto confirmed = tools.verifyAddress("ul. Polna 7a, 59-700 Bolesławiec");

    assertThat(unchecked.buildingExists()).isEqualTo("NIE_SPRAWDZONO");
    assertThat(confirmed.buildingExists()).isEqualTo("TAK");
    assertThat(confirmed.tercCode()).isEqualTo("0201011");
    assertThat(confirmed.latitude()).isNotNull();
    assertThat(confirmed.coordinatesOf()).isEqualTo("BUILDING");
    assertThat(confirmed.simcCode()).isEqualTo("0935989");
    assertThat(confirmed.note()).isNull();
    AddressCheckDto corrected = tools.verifyAddress("ul. Ponla 7a, 59-700 Bolesławiec");
    assertThat(corrected.street()).isEqualTo("Polna");
    assertThat(corrected.note()).contains("literówkę", "ul. Polna, Bolesławiec");
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");
    assertThat(tools.verifyAddress("ul. Polna 7a, 59-999 Bolesławiec").note()).contains("59-999 nie pasuje", "Bolesławiec");
    assertThat(tools.verifyAddress("ul. Polna 999, 59-700 Bolesławiec").buildingExists()).isEqualTo("NIE");
  }

  @Test
  void tellsThePostalCodeOfTheRegisterInsteadOfConfirmingTheGivenOne() throws Exception {
    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());

    AddressCheckDto confirmed = tools.verifyAddress("ul. Polna 7a, 59-700 Bolesławiec");
    assertThat(confirmed.postalCode()).isEqualTo("59-700");
    assertThat(confirmed.note()).isNull();

    AddressCheckDto wrong = tools.verifyAddress("ul. Polna 7a, 00-950 Bolesławiec");
    assertThat(wrong.postalCode()).isEqualTo("59-700");
    assertThat(wrong.givenPostalCode()).isEqualTo("00-950");
    assertThat(wrong.note()).contains("00-950 nie pasuje", "59-700");

    AddressCheckDto wrongWithTypo = tools.verifyAddress("ul. Ponla 7a, 00-950 Bolesławiec");
    assertThat(wrongWithTypo.note()).contains("literówkę", "00-950 nie pasuje", "59-700");

    // PRG has no code for this building, so the given one is not confirmed
    AddressCheckDto unknown = tools.verifyAddress("Tomisław 5, 00-950");
    assertThat(unknown.postalCode()).isNull();
    assertThat(unknown.givenPostalCode()).isEqualTo("00-950");
    assertThat(unknown.note()).contains("00-950", "nie sprawdzono");
  }

  /** The user may write "00950", so the guardrail must know the code in the form that the tool returns. */
  @Test
  void guardrailKnowsBothPostalCodesOfAnAddress() throws Exception {
    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());

    String output = callback("verifyAddress").call("{\"address\": \"ul. Polna 7a, 00-950 Bolesławiec\"}");

    assertThat(ToolFacts.of(output).postalCodes()).containsExactlyInAnyOrder("59-700", "00-950");
  }

  /** Every 7-digit number of a tool result must be known to the guardrail, otherwise a correct answer would be blocked. */
  @Test
  void guardrailKnowsAllSevenDigitNumbersOfResults() {
    jdbcTemplate.update("INSERT INTO terc_statistics (terc_code, year, area_m2, population) VALUES ('0201022', 2026, 289132120, 1866729)");
    jdbcTemplate.update("INSERT INTO terc_population (terc_code, year, population) VALUES ('0201022', 1995, 1635112), ('0201022', 2025, 1866729)");
    TercOutputGuardrail guardrail = new TercOutputGuardrail();

    for (String[] call : List.of(
        new String[]{"rankUnits", "{\"level\": \"COMMUNE\", \"metric\": \"POPULATION\", \"descending\": true, \"limit\": 3}"},
        new String[]{"getUnitHistory", "{\"tercCode\": \"0201022\"}"},
        new String[]{"verifyAddress", "{\"address\": \"ul. Polna 7a, 59-700 Bolesławiec\"}"})) {
      String output = callback(call[0]).call(call[1]);

      assertThat(output).contains("02010");
      assertThat(guardrail.verifyWithOutcome(output.replace("\"simcCode\":\"", "SIMC "), ToolFacts.of(output), List.of()).verified()).as(output).isTrue();
    }
  }

  private ToolCallback callback(String name) {
    return Arrays.stream(ToolCallbacks.from(tools)).filter(tool -> tool.getToolDefinition().name().equals(name)).findFirst().orElseThrow();
  }
}
