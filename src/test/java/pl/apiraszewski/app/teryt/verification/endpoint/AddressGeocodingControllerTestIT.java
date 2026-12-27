package pl.apiraszewski.app.teryt.verification.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.verification.domain.service.BuildingImportService;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AddressGeocodingControllerTestIT extends BaseIT {

  private static final double LAT = 51.264;
  private static final double LON = 15.569;

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private BuildingImportService importService;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void importAddresses() throws Exception {
    importService.importVoivodeship("02", "test.zip", new ClassPathResource("prg/02_test.gml").getInputStream());
    // Polna 7a stands alone, the other addresses are far away
    jdbcTemplate.update("UPDATE buildings SET geom = ST_SetSRID(ST_MakePoint(17.0, 51.0), 4326)");
    jdbcTemplate.update("UPDATE buildings SET geom = ST_SetSRID(ST_MakePoint(?, ?), 4326) WHERE simc = '0935989' AND ulic = '17011' AND house_no_norm = '7A'", LON, LAT);
  }

  @Test
  void findsNearestAddressAndCommune() throws Exception {
    mockMvc.perform(get("/v1/address/reverse?lat={lat}&lon={lon}", LAT + 0.0005, LON)).andExpect(status().isOk())
        .andExpect(jsonPath("$.commune.tercCode").value("0201011"))
        .andExpect(jsonPath("$.commune.voivodeship").value("dolnośląskie"))
        .andExpect(jsonPath("$.addressesChecked").value(true))
        .andExpect(jsonPath("$.addresses", hasSize(1)))
        .andExpect(jsonPath("$.addresses[0].simcCode").value("0935989"))
        .andExpect(jsonPath("$.addresses[0].ulicCode").value("17011"))
        .andExpect(jsonPath("$.addresses[0].distanceM", lessThan(56.0)));
    mockMvc.perform(get("/v1/address/reverse?lat={lat}&lon={lon}&radiusM=50", LAT + 0.0005, LON))
        .andExpect(jsonPath("$.addresses", empty()));
  }

  @Test
  void tellsWhenAddressesWereNotImported() throws Exception {
    jdbcTemplate.update("DELETE FROM buildings");
    jdbcTemplate.update("DELETE FROM building_import");

    mockMvc.perform(get("/v1/address/reverse?lat={lat}&lon={lon}", LAT, LON))
        .andExpect(jsonPath("$.commune.tercCode").value("0201011"))
        .andExpect(jsonPath("$.addressesChecked").value(false));
  }

  @Test
  void pointOutsidePolandHasNoCommune() throws Exception {
    mockMvc.perform(get("/v1/address/reverse?lat=48.85&lon=2.35")).andExpect(status().isOk())
        .andExpect(jsonPath("$.commune").doesNotExist())
        .andExpect(jsonPath("$.addresses", empty()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"lat=91&lon=20", "lat=52&lon=181", "lat=52&lon=21&radiusM=0", "lat=52&lon=21&radiusM=1001", "lat=NaN&lon=21", "lat=52"})
  void rejectsInvalidParameters(String query) throws Exception {
    mockMvc.perform(get("/v1/address/reverse?" + query)).andExpect(status().isBadRequest());
  }

  @Test
  void geocodesBuildingStreetAndLocality() throws Exception {
    jdbcTemplate.update("INSERT INTO simc_geography (symbol, longitude, latitude) VALUES ('0935989', 15.5, 51.2)");

    geocode("ul. Polna 7a, 59-700 Bolesławiec").andExpect(jsonPath("$.precision").value("BUILDING"))
        .andExpect(jsonPath("$.latitude").value(LAT)).andExpect(jsonPath("$.longitude").value(LON));
    geocode("ul. Polna 999, 59-700 Bolesławiec").andExpect(jsonPath("$.precision").value("STREET"))
        .andExpect(jsonPath("$.address.buildingExists").value(false));
    geocode("59-700 Bolesławiec").andExpect(jsonPath("$.precision").value("LOCALITY"))
        .andExpect(jsonPath("$.latitude").value(51.2));
    geocode("Nieistniejąca Wieś 5").andExpect(jsonPath("$.precision").value("NONE"))
        .andExpect(jsonPath("$.latitude").doesNotExist());
  }

  @Test
  void parseReturnsLocationOfConfirmedBuildingOnly() throws Exception {
    parse("ul. Polna 7a, 59-700 Bolesławiec").andExpect(jsonPath("$.latitude").value(LAT));
    parse("ul. Polna 999, 59-700 Bolesławiec").andExpect(jsonPath("$.latitude").doesNotExist());
  }

  private org.springframework.test.web.servlet.ResultActions geocode(String address) throws Exception {
    return mockMvc.perform(get("/v1/address/geocode").param("address", address)).andExpect(status().isOk());
  }

  private org.springframework.test.web.servlet.ResultActions parse(String address) throws Exception {
    return mockMvc.perform(post("/v1/verify-address/parse").contentType(MediaType.APPLICATION_JSON)
        .content("{\"rawAddress\": \"" + address + "\"}")).andExpect(status().isOk());
  }
}
