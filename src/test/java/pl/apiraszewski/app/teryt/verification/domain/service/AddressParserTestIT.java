package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = '|', value = {
      "ul. Polna 7, 59700 Bolesławiec        | 59-700 | 7",
      "59700 Bolesławiec, ul. Polna 7        | 59-700 | 7",
      "ul. Polna 7, 59–700 Bolesławiec       | 59-700 | 7",
      "ul. Polna 7, 59 - 700 Bolesławiec     | 59-700 | 7",
      "ul. Polna 10–12, 59-700 Bolesławiec   | 59-700 | 10-12",
      "ul. Polna 99999, Bolesławiec          |        | 99999"
  })
  void recognisesPostalCodeInOtherSpellings(String address, String postalCode, String houseNumber) {
    ParsedAddress result = parser.parse(address);

    assertThat(result.postalCode()).isEqualTo(postalCode);
    assertThat(result.houseNumber()).isEqualTo(houseNumber);
    assertThat(result.street().getSymUl()).isEqualTo("17011");
  }

  @ParameterizedTest
  @ValueSource(strings = {"15 lokal 4", "15 lok. 4", "15 lok 4", "15 mieszkanie 4", "15 mieszkania 4", "15 mieszk. 4", "15 m4", "15, m. 4", "15 m. nr 4"})
  void recognisesFlat(String number) {
    ParsedAddress result = parser.parse("ul. Polna " + number + ", Bolesławiec");

    assertThat(result.houseNumber()).isEqualTo("15");
    assertThat(result.apartmentNumber()).isEqualTo("4");
  }

  @ParameterizedTest
  @ValueSource(strings = {"Tomisław 5, Polska", "Tomisław 5 Polska", "Tomisław 5, Poland", "Tomisław 5, PL", "59-720 Tomisław 5, POLSKA."})
  void ignoresCountryAtTheEnd(String address) {
    ParsedAddress result = parser.parse(address);

    assertThat(result.city().getSymbol()).isEqualTo("0191856");
    assertThat(result.unrecognisedWords()).isFalse();
  }

  @Test
  void countryNameMayBePartOfALocalityOrStreet() {
    insertLocality("0202052", "9999906", "9999906", "01", "Probiercza Polska");
    insertStreet("0201011", BOLESLAWIEC, "99905", "ul.", "Polska", null);

    assertThat(parser.parse("Probiercza Polska").city().getSymbol()).isEqualTo("9999906");
    assertThat(parser.parse("Bolesławiec, ul. Polska").street().getSymUl()).isEqualTo("99905");
  }

  @ParameterizedTest(name = "{2} is {0} {1}")
  @CsvSource(delimiter = '|', value = {
      "Probierczego | Adama                | ul. Probierczego Adama 5",
      "Probierczego | Adama                | Probierczego A. 5",
      "Probierczego | gen. Wł.             | ul. gen. Władysława Probierczego 5",
      "Probierczego | rotmistrza Witolda   | ul. rtm. Witolda Probierczego 5",
      "Probierczego | płk. Jana            | ul. Pułkownika Jana Probierczego 5",
      "Probierczego | Księdza Biskupa Jana | ul. ks. bp. Jana Probierczego 5",
      "Probierczego |                      | ul. gen. Probierczego 5",
      "Świętego Probiercza |               | ul. św. Probiercza 5",
      "Góry Świętej Probierki |            | ul. Góry Św. Probierki 5",
      "św. Probiercza |                    | ul. Świętego Probiercza 5",
      "Nowe Osiedle |                      | Nowe Osiedle 5",
      "Stare Osiedle |                     | ul. Stare Osiedle 5"
  })
  void recognisesOtherSpellingsOfAStreet(String name1, String name2, String typed) {
    insertStreet("0201011", BOLESLAWIEC, "99906", "ul.", name1, name2);

    ParsedAddress result = parser.parse(typed + ", 59-700 Bolesławiec");

    assertThat(result.street()).isNotNull();
    assertThat(result.street().getSymUl()).isEqualTo("99906");
    assertThat(result.houseNumber()).isEqualTo("5");
  }

  @ParameterizedTest(name = "{2} is not {0} {1}")
  @CsvSource(delimiter = '|', value = {
      "Probiercza |                    | ul. św. Probiercza 5",
      "Świętego Probiercza |           | ul. Świętej Probiercza 5",
      "Probierczego | gen. Jana        | ul. Probierczego Adama 5",
      "Maja | 3                        | ul. Maja 5"
  })
  void doesNotTakeADifferentPatronForTheSameStreet(String name1, String name2, String typed) {
    insertStreet("0201011", BOLESLAWIEC, "99906", "ul.", name1, name2);

    ParsedAddress result = parser.parse(typed + ", 59-700 Bolesławiec");

    assertThat(result.street() == null || !result.street().getSymUl().equals("99906")).isTrue();
  }

  @ParameterizedTest(name = "{1} is {0}")
  @CsvSource(delimiter = '|', value = {
      "Probierze Wielkopolskie  | Probierze Wlkp.",
      "Probierze Mazowieckie    | Probierze Maz.",
      "Probierze Śląskie        | Probierze Śl.",
      "Probierze k. Próby       | Probierze k. Próby",
      "Probierze k. Próby       | Probierze koło Próby",
      "Święta Probiera          | Św. Probiera",
      "Osiedle Probiercze       | Osiedle Probiercze"
  })
  void recognisesOtherSpellingsOfALocality(String name, String typed) {
    insertLocality("0202052", "9999907", "9999907", "01", name);

    ParsedAddress result = parser.parse(typed + " 5");

    assertThat(result.city()).isNotNull();
    assertThat(result.city().getSymbol()).isEqualTo("9999907");
    assertThat(result.unrecognisedWords()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"8Ł", "5-oficyna", "30a-oficyna", "10/A", "10a1", "10BL1", "109/II", "A8", "B18d"})
  void recognisesUnusualHouseNumberAfterTheStreet(String number) {
    ParsedAddress result = parser.parse("ul. Polna " + number + ", Bolesławiec");

    assertThat(result.street()).isNotNull();
    assertThat(result.houseNumber()).isEqualTo(number);
  }

  @Test
  void wholeLocalityNameWinsOverShorterNameWithAStreet() {
    insertLocality("0202052", "9999908", "9999908", "01", "Probiercza");
    insertLocality("0201022", "9999909", "9999909", "01", "Probiercza Nowa");
    insertStreet("0202052", "9999908", "99907", "ul.", "Nowa", null);

    assertThat(parser.parse("Probiercza Nowa 33").city().getSymbol()).isEqualTo("9999909");
    assertThat(parser.parse("ul. Nowa 33, Probiercza").street().getSymUl()).isEqualTo("99907");
  }

  @Test
  void localityWithThePostalCodeWinsOverSameNameWithAStreetOfThatName() {
    insertLocality("0202052", "9999910", "9999910", "01", "Probierz");
    insertLocality("0201022", "9999911", "9999911", "01", "Probierz");
    insertStreet("0202052", "9999910", "99908", "ul.", "Probierz", null);
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-998', '0201022', '9999911', 2021)");

    assertThat(parser.parse("Probierz 16, 59-998 Probierz").city().getSymbol()).isEqualTo("9999911");
    assertThat(parser.parse("ul. Probierz 16, Probierz").street().getSymUl()).isEqualTo("99908");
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
