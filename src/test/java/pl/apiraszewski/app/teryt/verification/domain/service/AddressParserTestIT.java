package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.verification.domain.model.ParsedAddress;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Register peculiarities that occur in the full TERYT data but not in the regional test data.
 */
class AddressParserTestIT extends BaseIT {

  private static final String BOLESLAWIEC = "0935989";
  private static final String WROCLAW = "0986283";
  private static final String WROCLAW_STARE_MIASTO = "0986946";
  private static final String WROCLAW_KRZYKI = "0986544";

  @Autowired
  private AddressParser parser;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void streetRegisteredUnderCityDistrictBelongsToTheCity() {
    insertDistrict("0264059", WROCLAW_STARE_MIASTO, "Wrocław-Stare Miasto");
    insertStreet("0264059", WROCLAW_STARE_MIASTO, "99901", "ul.", "Probiercza", null);

    ParsedAddress result = parser.parse("ul. Probiercza 5, Wrocław");

    assertThat(result.city().getSymbol()).isEqualTo(WROCLAW);
    assertThat(result.street().getSymUl()).isEqualTo("99901");
    assertThat(result.ambiguous()).isFalse();
  }

  @Test
  void streetCrossingSeveralDistrictsIsNotAmbiguous() {
    insertDistrict("0264059", WROCLAW_STARE_MIASTO, "Wrocław-Stare Miasto");
    insertDistrict("0264039", WROCLAW_KRZYKI, "Wrocław-Krzyki");
    insertStreet("0264059", WROCLAW_STARE_MIASTO, "99901", "ul.", "Probiercza", null);
    insertStreet("0264039", WROCLAW_KRZYKI, "99901", "ul.", "Probiercza", null);

    ParsedAddress result = parser.parse("ul. Probiercza 5, Wrocław");

    assertThat(result.ambiguous()).isFalse();
    assertThat(result.street().getSymUl()).isEqualTo("99901");
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', quoteCharacter = '~', value = {
      "al.  | Aleje Probiercze  | al. Probiercze 65/79  | 65/79",
      "al.  | Aleje Probiercze  | Aleje Probiercze 65   | 65",
      "ul.  | Plac Probierczy   | Plac Probierczy 1     | 1",
      "ul.  | Pl. Probierczy    | pl. Probierczy 1      | 1",
      "rondo| Rondo Probiercze  | rondo Probiercze 2    | 2",
      "ul.  | Osiedle           | Osiedle 7             | 7",
      "al.  | Aleja \"Probiercza\" | al. Probiercza 3    | 3",
      "ul.  | Probierge'a       | ul. Probierge'a 4     | 4"
  })
  void streetTypeMayBePartOfTheRegisterName(String type, String name, String typed, String houseNumber) {
    insertStreet("0201011", BOLESLAWIEC, "99902", type, name, null);

    ParsedAddress result = parser.parse(typed + ", Bolesławiec");

    assertThat(result.street()).isNotNull();
    assertThat(result.street().getSymUl()).isEqualTo("99902");
    assertThat(result.houseNumber()).isEqualTo(houseNumber);
  }

  @Test
  void partOfAnotherLocalityDoesNotCompeteWithIndependentOne() {
    insertLocality("0202052", "9999901", "0852246", "00", "Bolesławiec");

    ParsedAddress result = parser.parse("ul. Nieistniejąca 5, Bolesławiec");

    assertThat(result.ambiguous()).isFalse();
    assertThat(result.city().getSymbol()).isEqualTo(BOLESLAWIEC);
  }

  @Test
  void exactSpellingWinsOverNameDifferingOnlyInDiacritics() {
    insertLocality("0202052", "9999904", "9999904", "01", "Probierków");
    insertLocality("0201022", "9999905", "9999905", "01", "Próbierków");

    assertThat(parser.parse("Próbierków 5").city().getSymbol()).isEqualTo("9999905");
    assertThat(parser.parse("PROBIERKÓW 5").city().getSymbol()).isEqualTo("9999904");
    assertThat(parser.parse("Probierkow 5").ambiguous()).isTrue();
  }

  @Test
  void longerLocalityNameWinsOverItsFirstWord() {
    insertLocality("0202052", "9999902", "9999902", "01", "Probiercza");
    insertLocality("0202052", "9999903", "9999903", "01", "Probiercza Wieś");

    assertThat(parser.parse("Probiercza Wieś 12").city().getSymbol()).isEqualTo("9999903");
  }

  @Test
  void streetsWithTheSameNameAreReportedAsAmbiguous() {
    insertStreet("0201011", BOLESLAWIEC, "99903", "ul.", "Probiercza", "Jana");
    insertStreet("0201011", BOLESLAWIEC, "99904", "ul.", "Probiercza", "Anny");

    ParsedAddress ambiguous = parser.parse("ul. Probiercza 5, Bolesławiec");
    assertThat(ambiguous.ambiguous()).isTrue();
    assertThat(ambiguous.city().getSymbol()).isEqualTo(BOLESLAWIEC);
    assertThat(ambiguous.street()).isNull();

    assertThat(parser.parse("ul. Anny Probiercza 5, Bolesławiec").street().getSymUl()).isEqualTo("99904");
  }

  private void insertDistrict(String code, String symbol, String name) {
    jdbcTemplate.update("DELETE FROM simc WHERE symbol = ?", symbol);
    insertLocality(code, symbol, symbol, "98", name);
  }

  private void insertLocality(String code, String symbol, String parentSymbol, String rm, String name) {
    jdbcTemplate.update("""
        INSERT INTO simc (id, code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from)
        VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, ?, '1', ?, ?, ?, 2021)""",
        code, code.substring(0, 2), code.substring(2, 4), code.substring(4, 6), code.substring(6), rm, name, symbol, parentSymbol);
  }

  private void insertStreet(String code, String symbol, String symUl, String type, String name1, String name2) {
    jdbcTemplate.update("""
        INSERT INTO ulic (id, code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from)
        VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 2021)""",
        code, code.substring(0, 2), code.substring(2, 4), code.substring(4, 6), code.substring(6), symbol, symUl, type, name1, name2);
  }
}
