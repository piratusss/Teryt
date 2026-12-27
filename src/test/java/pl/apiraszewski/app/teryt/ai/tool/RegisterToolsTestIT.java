package pl.apiraszewski.app.teryt.ai.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.ai.domain.guardrail.ToolFacts;
import pl.apiraszewski.app.teryt.ai.tool.model.LocalityDto;
import pl.apiraszewski.app.teryt.ai.tool.model.NearbyAddressesDto;
import pl.apiraszewski.app.teryt.ai.tool.model.PostalCodeDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RecordVersionDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RegisterChangeDto;
import pl.apiraszewski.app.teryt.ai.tool.model.RegisterResultDto;
import pl.apiraszewski.app.teryt.ai.tool.model.StreetDto;
import pl.apiraszewski.app.teryt.country.domain.model.CountryDetails;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportService;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class RegisterToolsTestIT extends BaseIT {

  private static final String BOLESLAWIEC = "0935989";

  @Autowired
  private RegisterTools tools;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private BuildingImportService importService;

  @BeforeEach
  void addBigCity() {
    locality("9961011", "96", "Wielkie Miasto", "9900001", "9900001");
    locality("9961028", "95", "Dzielnica", "9900002", "9900002");
    locality("9901022", "00", "Miasto Małe_", "9900003", "9900001");
    street("9961028", "9900002", "90001", "Żółta", "Adama");
    street("9901022", "9900003", "90001", "Żółta", "Adama");
    postalCode("98-001", "9961011", "9900001", "90001", 2021);
    postalCode("98-002", "9961011", "9900001", "90001", 2026);
    postalCode("98-003", "9961011", "9900001", null, 2026);
  }

  @Test
  void findsLocalitiesByExactNameBeforePartialOnes() {
    RegisterResultDto<LocalityDto> exact = tools.searchLocalities("BOLESLAWIEC", "02");
    assertThat(exact.total()).isEqualTo(1);
    assertThat(exact.items()).first().satisfies(item -> {
      assertThat(item.simcCode()).isEqualTo(BOLESLAWIEC);
      assertThat(item.kind()).isEqualTo("miasto");
      assertThat(item.tercCode()).isEqualTo("0201011");
      assertThat(item.voivodeship()).isEqualTo("dolnośląskie");
    });

    assertThat(tools.searchLocalities("miasto", "99").items()).extracting(LocalityDto::name).containsExactly("Wielkie Miasto", "Miasto Małe_");
    assertThat(tools.searchLocalities("małe_", "99").items()).extracting(LocalityDto::partOf).containsExactly("Wielkie Miasto");
    RegisterResultDto<LocalityDto> none = tools.searchLocalities("wielkie%miasto", null);
    assertThat(none.total()).isZero();
    assertThat(none.note()).contains("Nic nie znaleziono");
  }

  @Test
  void limitsLongResultsAndTellsTheirNumber() {
    RegisterResultDto<LocalityDto> many = tools.searchLocalities("ow", null);

    assertThat(many.items()).hasSize(RegisterTools.MAX_LOCALITIES);
    assertThat(many.total()).isGreaterThan(RegisterTools.MAX_LOCALITIES);
    assertThat(many.note()).contains(many.total().toString());
  }

  @Test
  void findsStreetsOfCityTogetherWithItsDistricts() {
    assertThat(tools.searchStreets("ul. Adama Zolta", "9900001", null).items())
        .extracting(StreetDto::street, StreetDto::simcCode).containsExactly(tuple("ul. Adama Żółta", "9900002"));
    assertThat(tools.searchStreets("Żółta", null, "9961011").items()).extracting(StreetDto::simcCode).containsExactly("9900002");
    assertThat(tools.searchStreets("żółta", null, "99").total()).isEqualTo(2);
    assertThat(tools.searchStreets(null, BOLESLAWIEC, null).total()).isGreaterThan(RegisterTools.MAX_STREETS);
    assertThat(tools.searchStreets(null, "0201011", null).total()).isEqualTo(tools.searchStreets(null, BOLESLAWIEC, null).total());
    assertThat(tools.searchStreets("Bolesławiec", BOLESLAWIEC, null).note()).contains("bez name");
    assertThatThrownBy(() -> tools.searchStreets(null, null, "02")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> tools.searchStreets("Polna", "1 OR 1=1", null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void findsPostalCodesInBothDirections() {
    assertThat(tools.findPostalCodes(null, "9900001", null).items()).extracting(PostalCodeDto::postalCode).containsExactly("98-002", "98-003");
    assertThat(tools.findPostalCodes(null, "9900001", "90001").items()).extracting(PostalCodeDto::postalCode).containsExactly("98-002");

    RegisterResultDto<PostalCodeDto> place = tools.findPostalCodes("98-002", null, null);
    assertThat(place.items()).singleElement().satisfies(item -> {
      assertThat(item.city()).isEqualTo("Wielkie Miasto");
      assertThat(item.streets()).containsExactly("ul. Adama Żółta");
      assertThat(item.year()).isEqualTo(2026);
    });
    assertThat(tools.findPostalCodes("98-999", null, null).total()).isZero();
    assertThatThrownBy(() -> tools.findPostalCodes("98999", null, null)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> tools.findPostalCodes(null, null, null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void findsCountriesByNameAndCode() {
    for (String query : List.of("niemcy", "Germany", "DE", "deu", "276")) {
      assertThat(tools.searchCountries(query).items()).as(query).extracting(CountryDetails::getAlpha2).containsExactly("DE");
    }
    assertThat(tools.searchCountries("country").total()).as("the header of the CSV file is not a country").isZero();
  }

  @Test
  void showsHistoryAndChangesOfLocalitiesAndStreets() {
    for (int year : new int[]{2021, 2026}) {
      jdbcTemplate.update("INSERT INTO simc_year (year) VALUES (?) ON CONFLICT DO NOTHING", year);
    }
    jdbcTemplate.update("INSERT INTO simc (code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from, year_to) "
        + "VALUES ('9902022', '99', '02', '02', '2', '04', '1', 'Dawna', '9900009', '9900009', 2021, 2024), "
        + "('9902022', '99', '02', '02', '2', '01', '1', 'Nowa', '9900009', '9900009', 2026, NULL)");

    RegisterResultDto<RecordVersionDto> history = tools.getRegisterHistory("9900009", null);
    assertThat(history.items()).extracting(RecordVersionDto::name, RecordVersionDto::kind).containsExactly(
        tuple("Dawna", "osada"), tuple("Nowa", "wieś"));
    assertThat(history.items()).extracting(RecordVersionDto::simcCode).containsOnly("9900009");
    assertThat(tools.getRegisterHistory("9900003", "90001").items()).extracting(RecordVersionDto::simcCode, RecordVersionDto::ulicCode)
        .containsExactly(tuple("9900003", "90001"));
    assertThat(tools.getRegisterHistory("9900003", "90001").items()).extracting(RecordVersionDto::locality).containsOnly("Miasto Małe_");
    assertThat(tools.getRegisterHistory(BOLESLAWIEC, null).items()).extracting(RecordVersionDto::commune).containsOnly("Bolesławiec");
    assertThatThrownBy(() -> tools.getRegisterHistory("1111111", null)).isInstanceOf(IllegalArgumentException.class);

    RegisterResultDto<RegisterChangeDto> changes = tools.findRegisterChanges("simc", "RENAMED", null, 2021, 2026);
    assertThat(changes.items()).singleElement().satisfies(item -> {
      assertThat(item.simcCode()).isEqualTo("9900009");
      assertThat(item.after().name()).isEqualTo("Nowa");
    });
    assertThat(tools.findRegisterChanges("SIMC", "RENAMED", "województwo dolnośląskie", 2021, 2026).total()).isZero();
    assertThatThrownBy(() -> tools.findRegisterChanges("SIMC", null, "Atlantyda", 2021, 2026)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void findsAddressesNearPointAndTellsWhenTheyWereNotImported() throws Exception {
    NearbyAddressesDto unchecked = tools.findAddressesNear(51.2645, 15.5697, 1000.0);
    assertThat(unchecked.note()).contains("Brak danych");

    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());
    assertThat(tools.findAddressesNear(51.2645, 15.5697, 1000.0).note()).isNull();
    assertThat(tools.findAddressesNear(0.0, 0.0, null).note()).contains("poza granicami");
    assertThatThrownBy(() -> tools.findAddressesNear(51.2, 15.5, 5000.0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void resultsKeepCodesInFieldsKnownToTheGuardrail() {
    ToolFacts streets = ToolFacts.of(callback("searchStreets").call("{\"name\": \"Żółta\", \"simcCode\": \"9900001\"}"));
    assertThat(streets.ulicCodes()).containsExactly("90001");
    assertThat(streets.simcCodes()).containsExactly("9900002");
    assertThat(streets.tercCodes()).containsExactly("9961028");
    assertThat(ToolFacts.of(callback("findPostalCodes").call("{\"simcCode\": \"9900001\"}")).postalCodes()).containsExactlyInAnyOrder("98-002", "98-003");
    assertThat(ToolFacts.of(callback("getDatasets").call("{}")).counts()).isNotEmpty();
  }

  private ToolCallback callback(String name) {
    return Arrays.stream(ToolCallbacks.from(tools)).filter(tool -> tool.getToolDefinition().name().equals(name)).findFirst().orElseThrow();
  }

  private void locality(String code, String kind, String name, String symbol, String mainSymbol) {
    jdbcTemplate.update("INSERT INTO simc (code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from) "
            + "VALUES (?, ?, ?, ?, ?, ?, '1', ?, ?, ?, 2021)",
        code, code.substring(0, 2), code.substring(2, 4), code.substring(4, 6), code.substring(6), kind, name, symbol, mainSymbol);
  }

  private void street(String code, String simc, String symbol, String mainName, String firstName) {
    jdbcTemplate.update("INSERT INTO ulic (code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, 'ul.', ?, ?, 2021)",
        code, code.substring(0, 2), code.substring(2, 4), code.substring(4, 6), code.substring(6), simc, symbol, mainName, firstName);
  }

  private void postalCode(String code, String terc, String simc, String ulic, int year) {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, ulic_code, year) VALUES (?, ?, ?, ?, ?)", code, terc, simc, ulic, year);
  }
}
