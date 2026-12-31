package pl.apiraszewski.app.teryt.verification.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;
import pl.apiraszewski.app.teryt.verification.domain.service.AddressVerificationService;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportService;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verification against the addresses of src/test/resources/prg/02_test.gml. */
class AddressVerificationTestIT extends BaseIT {

  @Autowired
  private AddressVerificationService service;
  @Autowired
  private BuildingImportService importService;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private MockMvc mockMvc;

  @BeforeEach
  void importAddresses() throws IOException {
    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());
  }

  @Test
  void confirmsIgnoringCase() {
    Map<String, Boolean> result = service.verifyAddressExists("0201011", "0935989", "17011", List.of("7A", "7a", "8"));

    assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of("7A", true, "7a", true, "8", false));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      "urban-rural commune code,          0201053, 0191856, ,      5,     true",
      "place without streets,             0201052, 0191856, ,      5,     true",
      "blank street means no street,      0201052, 0191856, '',    5,     true",
      "city district,                     0264039, 0986544, 17366, 10/12, true",
      "city district with city commune,   0264011, 0986544, 17366, 10/12, true",
      "city itself,                       0264011, 0986283, 17366, 10/12, true",
      "street given for a place without,  0201052, 0191856, 17011, 5,     false",
      "street without code is a street,   0201011, 0935989, ,      1,     false",
      "wrong commune,                     0202011, 0935989, 17011, 7a,    false",
      "unknown place,                     0201011, 9999999, ,      1,     false"
  })
  void verifiesAddress(String description, String teryt, String simc, String ulic, String houseNumber, boolean expected) {
    assertThat(service.verifyAddressExists(teryt, simc, ulic, List.of(houseNumber))).containsEntry(houseNumber, expected);
  }

  @Test
  void returnsNullWithoutImport() throws Exception {
    jdbcTemplate.update("DELETE FROM building_import");

    assertThat(service.verifyAddressExists("0201011", "0935989", "17011", List.of("7a"))).containsEntry("7a", null);
    assertThat(service.verifyAddressExists("0201011", "9999999", null, List.of("1"))).containsEntry("1", null);
    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, Bolesławiec").buildingExists()).isNull();
    mockMvc.perform(post("/v1/verify-address").contentType(MediaType.APPLICATION_JSON).content("""
            {"teryt": "0201011", "simc": "0935989", "ulic": "17011", "houseNumbers": ["7a"]}"""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].houseNo").value("7a"))
        .andExpect(jsonPath("$[0].exists").value(nullValue()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"02", "02010", "02010111", "020101a"})
  void rejectsInvalidCommuneCode(String teryt) throws Exception {
    mockMvc.perform(post("/v1/verify-address").contentType(MediaType.APPLICATION_JSON).content("""
            {"teryt": "%s", "simc": "0935989", "ulic": "17011", "houseNumbers": ["7a"]}""".formatted(teryt)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void parseConfirmsKnownAddress() {
    AddressParseResult result = service.parseAndVerifyAddress("ul. Polna 7a, 59-700 Bolesławiec");

    assertThat(result.buildingExists()).isTrue();
    assertThat(result.status()).isEqualTo("SUCCESS");
  }

  @Test
  void parseConfirmsAddressInPlaceWithoutStreets() {
    AddressParseResult result = service.parseAndVerifyAddress("Tomisław 5");

    assertThat(result.buildingExists()).isTrue();
    assertThat(result.houseNumber()).isEqualTo("5");
    assertThat(result.streetName()).isNull();
    assertThat(result.status()).isEqualTo("SUCCESS");
  }

  @Test
  void parseLeavesUnconfirmedAddressWithoutStreetPartial() {
    AddressParseResult result = service.parseAndVerifyAddress("Tomisław 6");

    assertThat(result.buildingExists()).isFalse();
    assertThat(result.status()).isEqualTo("PARTIAL");
  }

  @Test
  void parseDoesNotConfirmUnknownStreet() {
    AddressParseResult result = service.parseAndVerifyAddress("ul. Nieistniejąca 5, Tomisław");

    assertThat(result.simcCode()).isEqualTo("0191856");
    assertThat(result.buildingExists()).isNull();
    assertThat(result.status()).isEqualTo("PARTIAL");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      "Nieistniejąca 5, Tomisław",
      "Tomisław 5, Bolesławiec",
      "Tomisław 5, Nieistniejąca",
      "Tomisław 5 7",
      "Probiercza 5, Tomisław"
  })
  void parseDoesNotCheckAddressWithUnrecognisedWords(String rawAddress) {
    for (String[] street : new String[][]{{"99901", "Jana"}, {"99902", "Adama"}}) {
      jdbcTemplate.update("""
          INSERT INTO ulic (id, code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from)
          VALUES (gen_random_uuid(), '0201052', '02', '01', '05', '2', '0191856', ?, 'ul.', 'Probiercza', ?, 2021)
          """, street[0], street[1]);
    }

    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.buildingExists()).isNull();
    assertThat(result.status()).isIn("PARTIAL", "AMBIGUOUS");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      "Tomisław 5, 59-999 Bolesławiec",
      "Tomisław nr 5, 59-999 Tomisław",
      "59-999 Tomisław 5",
      "Tomisław 5, gmina Warta Bolesławiecka, powiat bolesławiecki, woj. dolnośląskie"
  })
  void parseConfirmsVillageAddressWithPostTownOrHigherUnits(String rawAddress) {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");

    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.simcCode()).isEqualTo("0191856");
    assertThat(result.buildingExists()).isTrue();
    assertThat(result.status()).isEqualTo("SUCCESS");
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      "'ul. Polna 7 A, Bolesławiec',     7A,     , true",
      "'ul. Polna 7 a Bolesławiec',      7a,     , true",
      "'ul. Polna 10 A, Bolesławiec',    10A,    , false",
      "'ul. Polna 7 a / 3, Bolesławiec', 7a,     3, true",
      "'ul. Polna 7a m 3, Bolesławiec',  7a,     3, true",
      "'ul. Polna 99 w Bolesławiec',     99,     , false"
  })
  void parseJoinsNumberWithSeparateLetter(String rawAddress, String houseNumber, String flat, boolean exists) {
    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.houseNumber()).isEqualTo(houseNumber);
    assertThat(result.apartmentNumber()).isEqualTo(flat);
    assertThat(result.buildingExists()).isEqualTo(exists);
  }

  @Test
  void parseChoosesTheOnlyVillageOfThatNameWithTheBuilding() {
    jdbcTemplate.update("""
        INSERT INTO simc (id, code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from)
        VALUES (gen_random_uuid(), '0201052', '02', '01', '05', '2', '01', '1', 'Tomisław', '9000001', '9000001', 2021)
        """);
    assertThat(service.parseAndVerifyAddress("Tomisław 5").status()).isEqualTo("AMBIGUOUS");

    for (String simc : List.of("0191856", "9000001")) {
      jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', ?, 2021)", simc);
    }
    AddressParseResult result = service.parseAndVerifyAddress("Tomisław 5, 59-999");
    assertThat(result.status()).isEqualTo("SUCCESS");
    assertThat(result.simcCode()).isEqualTo("0191856");
    assertThat(result.buildingExists()).isTrue();
    assertThat(service.parseAndVerifyAddress("Tomisław 5/2, 59-999").apartmentNumber()).isEqualTo("2");
    assertThat(service.parseAndVerifyAddress("Tomisław 6, 59-999").status()).isEqualTo("AMBIGUOUS");
    assertThat(service.parseAndVerifyAddress("Zmyślona 5, 59-999 Tomisław").status()).isEqualTo("AMBIGUOUS");

    jdbcTemplate.update("""
        INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location, house_no, house_no_norm, geom)
        VALUES (gen_random_uuid(), '0201052', '02', '01', '05', '9000001', 'Tomisław', '5', '5', ST_SetSRID(ST_MakePoint(17, 50), 4326))
        """);
    assertThat(service.parseAndVerifyAddress("Tomisław 5, 59-999").status()).isEqualTo("AMBIGUOUS");
  }

  @Test
  void parseChoosesTheOnlyStreetOfThatNameWithTheBuilding() {
    // a second street named "Polna" in the same town, as "Kamila Baczyńskiego" and "Krzysztofa Baczyńskiego" in Żary
    jdbcTemplate.update("""
        INSERT INTO ulic (id, code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from)
        VALUES (gen_random_uuid(), '0201011', '02', '01', '01', '1', '0935989', '99901', 'ul.', 'Polna', NULL, 2021)
        """);

    AddressParseResult result = service.parseAndVerifyAddress("ul. Polna 7a, 59-700 Bolesławiec");
    assertThat(result.status()).isEqualTo("SUCCESS");
    assertThat(result.ulicCode()).isEqualTo("17011");
    assertThat(result.buildingExists()).isTrue();

    AddressParseResult unknownNumber = service.parseAndVerifyAddress("ul. Polna 99, 59-700 Bolesławiec");
    assertThat(unknownNumber.status()).isEqualTo("AMBIGUOUS");
    assertThat(unknownNumber.ulicCode()).isNull();
    assertThat(unknownNumber.buildingExists()).isNull();
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      "'ul. Ponla 7a, 59-700 Bolesławiec',  0935989, 17011",
      "'ul. Polnaa 7a, Bolesławiec',        0935989, 17011",
      "'ul. Polna 7a, 59-998 Bolesławeic',  0935989, 17011",
      "'Tomisłw 5, 59-999',                 0191856,",
      "'Plna 7a, 59-700 Bolesławiec',       0935989, 17011",
      "'Tomisław Wilki 5, 59-997',           9000002,",
      "'Tomislav 5, 59-999 Tomislav',       0191856,"
  })
  void parseCorrectsATypoOnlyWhenTheBuildingExists(String rawAddress, String simc, String ulic) {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");

    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-998', '0201011', '0935989', 2021)");
    // two villages "Tomisław" fit the misspelled name of the third one, but not its postal code
    for (String[] village : new String[][]{{"9000001", "Tomisław"}, {"9000002", "Tomisław Wielki"}}) {
      jdbcTemplate.update("""
          INSERT INTO simc (id, code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from)
          VALUES (gen_random_uuid(), '0201022', '02', '01', '02', '2', '01', '1', ?, ?, ?, 2021)
          """, village[1], village[0], village[0]);
    }
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-997', '0201022', '9000002', 2021)");
    jdbcTemplate.update("""
        INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location, house_no, house_no_norm, geom)
        VALUES (gen_random_uuid(), '0201022', '02', '01', '02', '9000002', 'Tomisław Wielki', '5', '5', ST_SetSRID(ST_MakePoint(17, 50), 4326))
        """);

    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.simcCode()).isEqualTo(simc);
    assertThat(result.ulicCode()).isEqualTo(ulic);
    assertThat(result.buildingExists()).isTrue();
    // a corrected address is never reported as a complete match
    assertThat(result.status()).isEqualTo("PARTIAL");
    assertThat(result.rawAddress()).isEqualTo(rawAddress);
    assertThat(result.corrected()).isTrue();
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      "ul. Ponla 99, 59-700 Bolesławiec",
      "ul. Dolna 7a, 59-700 Bolesławiec",
      "ul. Polana 7a, 59-700 Bolesławiec",
      "ul. Polna 7a, Bolesławeic",
      "Tomisłw 5"
  })
  void parseDoesNotGuessWithoutEvidence(String rawAddress) {
    // "Polana" is a real street name elsewhere, so it is not a misspelled "Polna"
    jdbcTemplate.update("""
        INSERT INTO ulic (id, code, voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2, year_from)
        VALUES (gen_random_uuid(), '0201052', '02', '01', '05', '2', '0191856', '99901', 'ul.', 'Polana', NULL, 2021)
        """);

    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.buildingExists()).isNull();
    assertThat(result.ulicCode()).isNull();
    assertThat(result.status()).isIn("PARTIAL", "NOT_FOUND");
  }

  @Test
  void parseDoesNotTakeAPartOfAnotherLocalityNameForTheLocality() {
    // "Góra Pułaska" with a typo is not the village Góra: the postal code belongs elsewhere
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");

    AddressParseResult result = service.parseAndVerifyAddress("ul. Polna 7a, 59-999 Bolesławiec Pułaska");
    assertThat(result.buildingExists()).isNull();
    assertThat(result.status()).isEqualTo("PARTIAL");

    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, 59-700 Bolesławiec Centrum").status()).isEqualTo("SUCCESS");
    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, Bolesławiec Centrum").status()).isEqualTo("SUCCESS");
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      "'ul. Polna 7a, 59-999 Bolesławiec',  0935989, PARTIAL",
      "'Tomisław 5, 59-998',                0191856, PARTIAL",
      "'Tomisław 5, 59-999',                0191856, SUCCESS",
      "'Tomisław 5, 00-950',                0191856, SUCCESS",
      "'ul. Polna 7a, 59-700 Bolesławiec',  0935989, SUCCESS",
      "'ul. Polna 7a, 59-998 Bolesławiec',  0935989, PARTIAL",
      "'ul. Polna 7a, 00-950 Bolesławiec',  0935989, PARTIAL",
      "'ul. Polna 7a, Bolesławiec',         0935989, SUCCESS"
  })
  void parseReportsPostalCodeOfAnotherPlaceAsPartial(String rawAddress, String simc, String status) {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-998', '0201011', '0935989', 2021)");

    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    // the code of the building decides; PRG has none for Tomisław 5, so there only the commune is compared
    assertThat(result.simcCode()).isEqualTo(simc);
    assertThat(result.buildingExists()).isTrue();
    assertThat(result.status()).isEqualTo(status);
    assertThat(result.corrected()).isFalse();
  }

  @Test
  void parseAcceptsEveryPostalCodeOfTheBuildingEvenOfAnotherCommune() {
    jdbcTemplate.update("INSERT INTO post_code (post_code, terc_code, simc_code, year) VALUES ('59-999', '0201052', '0191856', 2021)");
    jdbcTemplate.update("""
        INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location, ulic, street, house_no, house_no_norm, post_code, geom)
        SELECT gen_random_uuid(), teryt, voivodeship, district, community, simc, location, ulic, street, house_no, house_no_norm, '59-999', geom
        FROM buildings WHERE simc = '0935989' AND ulic = '17011' AND house_no_norm = '7A'
        """);

    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, 59-700 Bolesławiec").status()).isEqualTo("SUCCESS");
    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, 59-999 Bolesławiec").status()).isEqualTo("SUCCESS");
    assertThat(service.parseAndVerifyAddress("ul. Polna 7a, 59-701 Bolesławiec").status()).isEqualTo("PARTIAL");
  }

  @Test
  void parseEndpointReturnsCorrectedFlag() throws Exception {
    for (String[] address : new String[][]{{"ul. Ponla 7a, Bolesławiec", "true"}, {"ul. Polna 7a, Bolesławiec", "false"}}) {
      mockMvc.perform(post("/v1/verify-address/parse").contentType(MediaType.APPLICATION_JSON)
              .content("{\"rawAddress\": \"" + address[0] + "\"}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.corrected").value(Boolean.parseBoolean(address[1])));
    }
  }

  @Test
  void parseRecognisesNumberWithTwoLetters() {
    jdbcTemplate.update("UPDATE buildings SET house_no = '1EJ', house_no_norm = '1EJ' WHERE simc = '0191856'");

    AddressParseResult result = service.parseAndVerifyAddress("Tomisław 1EJ");

    assertThat(result.houseNumber()).isEqualTo("1EJ");
    assertThat(result.buildingExists()).isTrue();
  }

  @Test
  void localityPartWithoutOwnAddressesIsNotChecked() {
    // Kluków is a part of Tomisław and PRG lists its buildings under Tomisław
    assertThat(service.verifyAddressExists("0201052", "1063586", null, List.of("5"))).containsEntry("5", null);

    jdbcTemplate.update("UPDATE buildings SET simc = '1063586' WHERE simc = '0191856'");
    assertThat(service.verifyAddressExists("0201052", "1063586", null, List.of("5"))).containsEntry("5", true);
    assertThat(service.verifyAddressExists("0201052", "1063586", null, List.of("6"))).containsEntry("6", false);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      "'ul. Polna 7a/3, Bolesławiec',  7a,    3, true",
      "'ul. Polna 10/12, Bolesławiec', 10/12, ,  true",
      "'ul. Polna 99/3, Bolesławiec',  99/3,  ,  false",
      "'Tomisław 5/2',                 5,     2, true"
  })
  void parseTreatsNumberAfterSlashAsFlatOnlyWhenBuildingIsUnknown(String rawAddress, String houseNumber, String flat, boolean exists) {
    AddressParseResult result = service.parseAndVerifyAddress(rawAddress);

    assertThat(result.houseNumber()).isEqualTo(houseNumber);
    assertThat(result.apartmentNumber()).isEqualTo(flat);
    assertThat(result.buildingExists()).isEqualTo(exists);
  }
}
