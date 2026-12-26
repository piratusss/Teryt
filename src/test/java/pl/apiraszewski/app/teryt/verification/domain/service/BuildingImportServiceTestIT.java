package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.exception.BuildingImportException;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport;
import pl.apiraszewski.app.teryt.verification.domain.model.PrgAddress;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** Runs without the test-managed transaction, because the import must really commit and roll back. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class BuildingImportServiceTestIT extends BaseIT {

  @Autowired
  private BuildingImportService service;
  @Autowired
  private BuildingImportRepository repository;
  @Autowired
  private TransactionTemplate transactionTemplate;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @AfterEach
  void removeImportedData() {
    jdbcTemplate.update("DELETE FROM buildings");
    jdbcTemplate.update("DELETE FROM building_import");
  }

  @Test
  void loadsAddressesWithRegisterCodes() throws IOException {
    BuildingImportReport report = importFile(testFile());

    assertThat(report.loaded()).isEqualTo(5);
    assertThat(report.rejected()).isEqualTo(1);
    assertThat(report.rejections()).singleElement().satisfies(rejection -> {
      assertThat(rejection.reason()).isEqualTo("NO_SIMC");
      assertThat(rejection.place()).isEqualTo("Templewo PGR");
    });

    Map<String, Object> first = building(1);
    assertThat(first).containsEntry("house_no", "7a").containsEntry("house_no_norm", "7A").containsEntry("ulic", "17011")
        .containsEntry("teryt", "0201011").containsEntry("post_code", "59-700");
    assertThat((Double) first.get("lon")).isCloseTo(17.475939, within(1e-6));
    assertThat((Double) first.get("lat")).isCloseTo(50.326332, within(1e-6));

    assertThat(building(2)).containsEntry("teryt", "0201052").containsEntry("post_code", null)
        .containsEntry("ulic", null).containsEntry("street", null);
    assertThat(building(3)).containsEntry("post_code", null).containsEntry("ulic", "17366");
    assertThat(building(4)).containsEntry("ulic", null).containsEntry("street", "Akacjowa & Dębowa");
  }

  /** A lost connection is not a damaged file: the import service reports IllegalStateException of the source as damage. */
  @Test
  void databaseErrorDuringCopyIsNotReportedAsDamagedFile() {
    PrgAddress address = new PrgAddress(UUID.randomUUID(), "0935989", "Bolesławiec", null, null, "1", null, 1.0, 1.0, null);

    assertThatThrownBy(() -> transactionTemplate.execute(status -> repository.stage(consumer -> {
      try {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
          connection.abort(Runnable::run);
          return null;
        });
        for (int i = 0; i < 100_000; i++) {
          consumer.accept(address);
        }
      } catch (IllegalStateException e) {
        throw new AssertionError("reported as damaged", e);
      }
    }))).isInstanceOf(RuntimeException.class);
  }

  @Test
  void repeatedImportReplacesVoivodeship() throws IOException {
    importFile(testFile());
    importFile(testFile());

    assertThat(countBuildings()).isEqualTo(5);
    assertThat(service.getReports()).singleElement().satisfies(report -> {
      assertThat(report.voivodeship()).isEqualTo("02");
      assertThat(report.sourceFile()).isEqualTo("test.zip");
      assertThat(report.loaded()).isEqualTo(5);
      assertThat(report.rejections()).hasSize(1);
    });
  }

  @Test
  void importKeepsOtherVoivodeships() throws IOException {
    jdbcTemplate.update("""
        INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location, house_no, house_no_norm, geom)
        VALUES (gen_random_uuid(), '1610043', '16', '10', '04', '0502760', 'Wierzbiec', '1', '1', ST_SetSRID(ST_MakePoint(17, 50), 4326))
        """);

    importFile(testFile());

    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM buildings WHERE voivodeship = '16'", Integer.class)).isEqualTo(1);
  }

  @Test
  void rejectsAddressesUnknownToTheRegister() throws IOException {
    BuildingImportReport report = importFile(replace(testFile(), ">0191856<", ">9999999<"));

    assertThat(report.rejections()).extracting(BuildingImportReport.Rejection::reason)
        .containsExactlyInAnyOrder("NO_SIMC", "UNKNOWN_SIMC");
  }

  @Test
  void keepsOldDataWhenNothingMatchesRegister() throws IOException {
    importFile(testFile());
    byte[] unknownPlaces = testFile();
    for (String simc : new String[]{"0935989", "0191856", "0986283"}) {
      unknownPlaces = replace(unknownPlaces, ">" + simc + "<", "><");
    }
    byte[] gml = unknownPlaces;

    assertThatThrownBy(() -> importFile(gml)).isInstanceOf(BuildingImportException.class);
    assertThat(countBuildings()).isEqualTo(5);
    assertThat(service.getReports()).singleElement().extracting(BuildingImportReport::loaded).isEqualTo(5);
  }

  @Test
  void keepsOldDataWhenTooManyAddressesAreRejected() throws IOException {
    importFile(testFile());
    String gml = new String(testFile(), StandardCharsets.UTF_8);
    int start = gml.lastIndexOf("\t<gml:featureMember>");
    int end = gml.indexOf("</gml:FeatureCollection>");
    String address = gml.substring(start, end);
    StringBuilder many = new StringBuilder(gml.substring(0, start));
    for (int i = 0; i < 1000; i++) {
      String copy = address.replace("-000000000006<", "-%012d<".formatted(1000 + i));
      many.append(i < 20 ? copy.replace("#M1", "#M4") : copy);
    }
    many.append(gml.substring(end));

    assertThatThrownBy(() -> importFile(many.toString().getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(BuildingImportException.class).hasMessageContaining("rejected");
    assertThat(countBuildings()).isEqualTo(5);
  }

  @Test
  void keepsOldDataWhenStreetsDoNotMatchRegister() throws IOException {
    importFile(testFile());
    byte[] unknownStreets = replace(replace(testFile(), ">17011<", ">99998<"), ">17366<", ">99999<");

    assertThatThrownBy(() -> importFile(unknownStreets))
        .isInstanceOf(BuildingImportException.class).hasMessageContaining("street");
    assertThat(countBuildings()).isEqualTo(5);
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM buildings WHERE ulic = '17011'", Integer.class)).isPositive();
  }

  @Test
  void reportsAddressesWithUnknownStreet() throws IOException {
    assertThat(importFile(testFile()).unknownStreet()).isEqualTo(1);
  }

  @Test
  void keepsOldDataWhenFileIsTruncated() throws IOException {
    importFile(testFile());
    byte[] gml = testFile();

    assertThatThrownBy(() -> importFile(Arrays.copyOf(gml, gml.length * 9 / 10))).isInstanceOf(BuildingImportException.class);
    assertThat(countBuildings()).isEqualTo(5);
  }

  @Test
  void keepsSpecialCharactersOfTheCopyFormat() throws IOException {
    importFile(replace(testFile(), "Akacjowa &amp; Dębowa", "A\\N\\t\"B\""));

    assertThat(building(4)).containsEntry("street", "A\\N\\t\"B\"");
  }

  private BuildingImportReport importFile(byte[] gml) {
    return service.importVoivodeship("02", "test.zip", new ByteArrayInputStream(gml));
  }

  private Map<String, Object> building(int number) {
    return jdbcTemplate.queryForMap(
        "SELECT b.*, ST_X(geom) AS lon, ST_Y(geom) AS lat FROM buildings b WHERE prg_id = ?::uuid",
        "00000000-0000-4000-8000-%012d".formatted(number));
  }

  private int countBuildings() {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM buildings", Integer.class);
  }

  private static byte[] replace(byte[] gml, String from, String to) {
    return new String(gml, StandardCharsets.UTF_8).replace(from, to).getBytes(StandardCharsets.UTF_8);
  }

  private static byte[] testFile() throws IOException {
    return new ClassPathResource("prg/02_test.gml").getContentAsByteArray();
  }
}
