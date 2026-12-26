package pl.apiraszewski.app.teryt.common;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo.ImportStatus;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.simc.domain.service.SimcImportService;
import pl.apiraszewski.app.teryt.terc.domain.service.TercImportService;
import pl.apiraszewski.app.teryt.ulic.domain.service.UlicImportService;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs without the test-managed transaction, because the behaviour under test depends on real commits and rollbacks.
 * Every test works on year 2050, which {@link #restoreRegisters()} removes again.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RegisterImportTestIT extends BaseIT {

  private static final int YEAR = 2050;
  private static final String CACHE_KEY = "stale-entry";

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EntityManager entityManager;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private TransactionTemplate transactionTemplate;
  @Autowired
  private CacheManager cacheManager;
  @Autowired
  private ImportJobTracker jobTracker;
  @Autowired
  private TercImportService tercImportService;
  @Autowired
  private SimcImportService simcImportService;
  @Autowired
  private UlicImportService ulicImportService;

  enum AsyncRegister {
    SIMC("simc", CacheConfig.CACHE_SIMC_CITIES,
        "WOJ;POW;GMI;RODZ_GMI;RM;MZ;NAZWA;SYM;SYMPOD;STAN_NA\n02;01;01;1;01;1;Testowo;9000001;9000001;2050-01-01\n",
        "INSERT INTO simc (code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod, year_from) "
            + "VALUES ('0201011', '02', '01', '01', '1', '01', '1', 'Testowo', '9000001', '9000001', 2050)"),
    ULIC("ulic", CacheConfig.CACHE_ULIC_STREETS,
        "WOJ;POW;GMI;RODZ_GMI;SYM;SYM_UL;CECHA;NAZWA_1;NAZWA_2;STAN_NA\n02;01;01;1;9000001;90001;ul.;Testowa;;2050-01-01\n",
        "INSERT INTO ulic (code, voivodeship, district, community, category, sym, sym_ul, type, name_1, year_from) "
            + "VALUES ('0201011', '02', '01', '01', '1', '9000001', '90001', 'ul.', 'Testowa', 2050)");

    private final String table;
    private final String cache;
    private final String csv;
    private final String insertSql;

    AsyncRegister(String table, String cache, String csv, String insertSql) {
      this.table = table;
      this.cache = cache;
      this.csv = csv;
      this.insertSql = insertSql;
    }

    String csvWithoutRequiredColumn() {
      return csv.replace(";SYM;", ";UNKNOWN;");
    }
  }

  @BeforeEach
  @AfterEach
  void restoreRegisters() {
    for (String table : List.of("terc", "simc", "ulic")) {
      jdbcTemplate.update("DELETE FROM " + table + " WHERE year_from = ?", YEAR);
      jdbcTemplate.update("UPDATE " + table + " SET year_to = NULL WHERE year_to = ?", YEAR - 1);
      jdbcTemplate.update("DELETE FROM " + table + "_year WHERE year = ?", YEAR);
    }
    cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  void failedAsyncReimportKeepsExistingRecords(AsyncRegister register) throws Exception {
    jdbcTemplate.update(register.insertSql);
    jdbcTemplate.update("INSERT INTO " + register.table + "_year (year) VALUES (?)", YEAR);

    ImportJobInfo job = importAsync(register, register.csvWithoutRequiredColumn());

    assertEquals(ImportStatus.FAILED, job.getStatus());
    assertEquals(1, countRecordsFrom2050(register));
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  void asyncJobIsFailedWhenCommitFails(AsyncRegister register) throws Exception {
    jdbcTemplate.execute("CREATE OR REPLACE FUNCTION reject_commit() RETURNS trigger AS "
        + "$$ BEGIN RAISE EXCEPTION 'commit rejected by test'; END; $$ LANGUAGE plpgsql");
    jdbcTemplate.execute("CREATE CONSTRAINT TRIGGER reject_commit AFTER INSERT ON " + register.table
        + "_year DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION reject_commit()");
    try {
      ImportJobInfo job = importAsync(register, register.csv);

      assertEquals(ImportStatus.FAILED, job.getStatus());
      assertEquals(0, countRecordsFrom2050(register));
    } finally {
      jdbcTemplate.execute("DROP TRIGGER reject_commit ON " + register.table + "_year");
      jdbcTemplate.execute("DROP FUNCTION reject_commit()");
    }
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  void successfulAsyncImportEvictsDependentCaches(AsyncRegister register) throws Exception {
    fillCaches(register.cache, CacheConfig.CACHE_AUTOCOMPLETE);

    ImportJobInfo job = importAsync(register, register.csv);

    assertEquals(ImportStatus.COMPLETED, job.getStatus());
    assertEquals(1, countRecordsFrom2050(register));
    assertCachesEvicted(register.cache, CacheConfig.CACHE_AUTOCOMPLETE);
  }

  @Test
  void tercImportEvictsDependentCachesOnlyAfterCommit() {
    String[] caches = {
        CacheConfig.CACHE_VOIVODESHIPS, CacheConfig.CACHE_TERC_DETAILS, CacheConfig.CACHE_VOIVODESHIPS_BORDER,
        CacheConfig.CACHE_TERC_TREE, CacheConfig.CACHE_AUTOCOMPLETE, CacheConfig.CACHE_AI_QUERY
    };
    fillCaches(caches);

    transactionTemplate.executeWithoutResult(status -> {
      importTerc("99;01;01;1;Testowo;gmina wiejska;2050-01-01\n");
      for (String cache : caches) {
        assertNotNull(cacheManager.getCache(cache).get(CACHE_KEY), cache + " evicted before commit");
      }
    });

    assertCachesEvicted(caches);
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  void uploadOfOlderYearIsRejectedWithConflict(AsyncRegister register) throws Exception {
    assertOlderYearRejected(register.table, register.csv.replace("2050-01-01", "2000-01-01"));
  }

  @Test
  void uploadOfOlderTercYearIsRejectedWithConflict() throws Exception {
    assertOlderYearRejected("terc",
        "WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n99;01;01;1;Testowo;gmina wiejska;2000-01-01\n");
  }

  /** Rolled back by the test transaction, because it rewrites the whole TERC history. */
  @Test
  @Transactional
  void importOfAllBundledTercFilesStillWorksOnPopulatedDatabase() throws Exception {
    tercImportService.importAllTerc();
    tercImportService.importAllTerc();

    entityManager.flush();

    assertEquals(0, jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM terc a JOIN terc b ON a.code = b.code AND a.id < b.id
        WHERE a.year_from <= COALESCE(b.year_to, 9999) AND b.year_from <= COALESCE(a.year_to, 9999)
        """, Integer.class));
  }

  /** SQL migrations store a missing second name as '', while the CSV importer reads it as null. */
  @Test
  @Transactional
  void ulicImportCreatesNewVersionsOnlyForChangedStreets() throws Exception {
    Integer priorYear = jdbcTemplate.queryForObject("SELECT MAX(year) FROM ulic_year", Integer.class);
    for (String symUl : List.of("90001", "90002")) {
      jdbcTemplate.update("INSERT INTO ulic (code, voivodeship, district, community, category, sym, sym_ul, type, name_1, "
          + "name_2, year_from) VALUES ('0201011', '02', '01', '01', '1', '9000001', ?, 'ul.', 'Testowa', '', ?)", symUl, priorYear);
    }

    ulicImportService.importUlic(new StringReader("""
        WOJ;POW;GMI;RODZ_GMI;SYM;SYM_UL;CECHA;NAZWA_1;NAZWA_2;STAN_NA
        02;01;01;1;9000001;90001;ul.;Testowa;;2050-01-01
        02;01;01;1;9000001;90002;ul.;Testowa;Anna;2050-01-01
        """));

    String versions = "SELECT year_from || '-' || COALESCE(year_to::text, '') FROM ulic "
        + "WHERE sym = '9000001' AND sym_ul = ? ORDER BY year_from";
    assertEquals(List.of(priorYear + "-"), jdbcTemplate.queryForList(versions, String.class, "90001"));
    assertEquals(List.of(priorYear + "-2049", "2050-"), jdbcTemplate.queryForList(versions, String.class, "90002"));
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  @Transactional
  void reimportOfTheSameYearReopensRecordsClosedByIt(AsyncRegister register) throws Exception {
    Integer priorYear = jdbcTemplate.queryForObject("SELECT MAX(year) FROM " + register.table + "_year", Integer.class);
    jdbcTemplate.update(register.insertSql.replace("2050)", priorYear + ")"));

    importSync(register, register.csv.replace("Testow", "Zmienion"));
    importSync(register, register.csv);

    String key = register == AsyncRegister.SIMC ? "symbol" : "sym";
    assertEquals(List.of(priorYear + "-"), jdbcTemplate.queryForList("SELECT year_from || '-' || COALESCE(year_to::text, '') FROM "
        + register.table + " WHERE " + key + " = '9000001'", String.class));
  }

  /** The delta closes changed and removed records, adds new ones and leaves the others alone, also when repeated. */
  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  @Transactional
  void importWritesOnlyDifferences(AsyncRegister register) throws Exception {
    int priorYear = jdbcTemplate.queryForObject("SELECT MAX(year) FROM " + register.table + "_year", Integer.class);
    jdbcTemplate.update("DELETE FROM " + register.table);
    String header = register.csv.lines().findFirst().orElseThrow() + "\n";
    String row = register.csv.lines().skip(1).findFirst().orElseThrow() + "\n";
    for (String symbol : List.of("9000001", "9000002", "9000003")) {
      jdbcTemplate.update(register.insertSql.replace("2050)", priorYear + ")").replace("9000001", symbol));
    }
    String csv = header + row
        + row.replace("9000001", "9000002").replace("Testow", "Zmienion")
        + row.replace("9000001", "9000004");

    for (int i = 0; i < 2; i++) {
      importSync(register, csv);

      String key = register == AsyncRegister.SIMC ? "symbol" : "sym";
      assertEquals(List.of(
          "9000001 " + priorYear + "-",
          "9000002 " + priorYear + "-2049",
          "9000002 2050-",
          "9000003 " + priorYear + "-2049",
          "9000004 2050-"
      ), jdbcTemplate.queryForList("SELECT " + key + " || ' ' || year_from || '-' || COALESCE(year_to::text, '') FROM "
          + register.table + " ORDER BY 1", String.class));
    }
  }

  @ParameterizedTest
  @EnumSource(AsyncRegister.class)
  @Transactional
  void firstImportWritesAllRecords(AsyncRegister register) throws Exception {
    jdbcTemplate.update("DELETE FROM " + register.table);
    jdbcTemplate.update("DELETE FROM " + register.table + "_year");

    importSync(register, "\uFEFF" + register.csv);
    entityManager.flush();

    assertEquals(1, count(register.table));
    assertEquals("0201011", jdbcTemplate.queryForObject(
        "SELECT code FROM " + register.table + " WHERE year_from = 2050 AND year_to IS NULL", String.class));
    assertEquals(List.of(YEAR), jdbcTemplate.queryForList("SELECT year FROM " + register.table + "_year", Integer.class));
  }

  private void importSync(AsyncRegister register, String csv) throws IOException {
    if (register == AsyncRegister.SIMC) {
      simcImportService.importSimc(new StringReader(csv));
    } else {
      ulicImportService.importUlic(new StringReader(csv));
    }
  }

  private ImportJobInfo importAsync(AsyncRegister register, String csv) throws Exception {
    UUID jobId = jobTracker.createJob(register.name()).getJobId();
    byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
    CompletableFuture<UUID> result = register == AsyncRegister.SIMC
        ? simcImportService.importSimcAsync(bytes, jobId)
        : ulicImportService.importUlicAsync(bytes, jobId);
    result.exceptionally(ex -> null).get(60, TimeUnit.SECONDS);
    return jobTracker.getJob(jobId).orElseThrow();
  }

  private void importTerc(String row) {
    try {
      tercImportService.importTerc(new StringReader("WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n" + row));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private void assertOlderYearRejected(String table, String csv) throws Exception {
    long before = count(table);

    transactionTemplate.executeWithoutResult(status -> {
      status.setRollbackOnly();
      try {
        mockMvc.perform(multipart("/v1/" + table + "/csv/upload")
                .file(new MockMultipartFile("file", csv.getBytes(StandardCharsets.UTF_8)))
                .with(user("admin").roles("ADMIN")))
            .andExpect(status().isConflict());
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });

    assertEquals(before, count(table));
  }

  private void fillCaches(String... names) {
    for (String name : names) {
      cacheManager.getCache(name).put(CACHE_KEY, "stale");
    }
  }

  private void assertCachesEvicted(String... names) {
    for (String name : names) {
      assertNull(cacheManager.getCache(name).get(CACHE_KEY), name + " still holds stale data");
    }
  }

  private int countRecordsFrom2050(AsyncRegister register) {
    return jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM " + register.table + " WHERE year_from = ?", Integer.class, YEAR);
  }

  private long count(String table) {
    return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
  }
}
