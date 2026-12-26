package pl.apiraszewski.app.teryt.verification.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
