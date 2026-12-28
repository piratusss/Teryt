package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.io.input.BOMInputStream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.infrastructure.cache.AfterCommitCacheEvictor;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.NewerYearImportedException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercImportedEvent;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercYearEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * This class handles importing TERC data into the database applying delta changes per year (SCD-2).
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(rollbackFor = Exception.class)
public class TercImportService {

  private static final int MIN_RECORD_SIZE = 7;
  private static final String COL_WOJ = "WOJ";
  private static final String COL_POW = "POW";
  private static final String COL_GMI = "GMI";
  private static final String COL_RODZ = "RODZ";
  private static final String COL_NAZWA = "NAZWA";
  private static final String COL_NAZWA_DOD = "NAZWA_DOD";
  private static final String COL_STAN_NA = "STAN_NA";

  private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
      .setDelimiter(';')
      .setHeader()
      .setSkipHeaderRecord(true)
      .setIgnoreEmptyLines(true)
      .setTrim(true)
      .build();

  private final TercRepository tercRepository;
  private final TercYearRepository tercYearRepository;
  private final AfterCommitCacheEvictor cacheEvictor;
  private final ApplicationEventPublisher eventPublisher;

  /**
   * Imports Terc data from a CSV file into the database.
   *
   * @param file The CSV file to import.
   * @throws IOException If an I/O error occurs.
   */
  public void importTerc(MultipartFile file) throws IOException {
    try (Reader reader = new BufferedReader(new InputStreamReader(
        BOMInputStream.builder().setInputStream(file.getInputStream()).get(),
        StandardCharsets.UTF_8))) {
      importTerc(reader);
    }
  }

  /**
   * Imports all Terc data CSV files from classpath (/csv/terc/TERC_Urzedowy_*.csv) in chronological order.
   *
   * @throws IOException If an I/O error occurs.
   */
  public void importAllTerc() throws IOException {
    SortedMap<Year, List<CSVRecord>> recordsByYear = readBundledFiles();
    if (!recordsByYear.isEmpty()) {
      importYears(recordsByYear);
    }
  }

  private SortedMap<Year, List<CSVRecord>> readBundledFiles() throws IOException {
    PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    Resource[] resources = resolver.getResources("classpath*:/csv/terc/TERC_Urzedowy_*.csv");
    Arrays.sort(resources, Comparator.comparing(r -> Objects.toString(r.getFilename(), "")));
    log.info("Found {} TERC CSV files to import", resources.length);

    SortedMap<Year, List<CSVRecord>> recordsByYear = new TreeMap<>();
    for (Resource resource : resources) {
      log.info("Reading TERC file: {}", resource.getFilename());
      try (Reader in = new BufferedReader(new InputStreamReader(
          BOMInputStream.builder().setInputStream(resource.getInputStream()).get(),
          StandardCharsets.UTF_8))) {
        List<CSVRecord> records = parseRecords(in);
        if (!records.isEmpty()) {
          recordsByYear.put(retrieveYearFromRecord(records.getFirst()), records);
        }
      }
    }
    return recordsByYear;
  }

  private void importYears(SortedMap<Year, List<CSVRecord>> recordsByYear) {
    throwIfNewerYearNotIn(recordsByYear);
    recordsByYear.forEach(this::importYear);
    eventPublisher.publishEvent(new TercImportedEvent(recordsByYear.lastKey()));
  }

  /** Newer years are fine as long as this run imports them too, in chronological order. */
  private void throwIfNewerYearNotIn(SortedMap<Year, List<CSVRecord>> recordsByYear) {
    List<Year> yearsNotReimported = tercYearRepository.findAllYearsOrdered().stream()
        .filter(year -> !recordsByYear.containsKey(year))
        .toList();
    NewerYearImportedException.throwIfAnyNewer("TERC", recordsByYear.firstKey(), yearsNotReimported);
  }

  /**
   * Cleans all TERC and TERC year records and re-imports all CSV files from scratch. Refuses to do it when the
   * register holds a newer year than the files, for example from synchronisation, because that year would be lost.
   *
   * @throws IOException If an I/O error occurs.
   */
  public void reimportAllTerc() throws IOException {
    SortedMap<Year, List<CSVRecord>> recordsByYear = readBundledFiles();
    if (recordsByYear.isEmpty()) {
      return;
    }
    throwIfNewerYearNotIn(recordsByYear);

    log.info("Cleaning up all TERC data before full re-import");
    tercRepository.deleteAllInBatch();
    tercYearRepository.deleteAllInBatch();
    importYears(recordsByYear);
  }

  /**
   * Imports all available TERC data from default CSV files into the database.
   *
   * @throws IOException If an I/O error occurs.
   */
  @Deprecated
  public void importTerc() throws IOException {
    importAllTerc();
  }

  /**
   * Imports Terc data from a CSV file into the database, storing delta changes per year.
   *
   * @param reader The reader for the CSV file to be imported.
   * @throws IOException if an I/O error occurs while reading the CSV file.
   */
  public void importTerc(Reader reader) throws IOException {
    List<CSVRecord> recordsList = parseRecords(reader);
    if (recordsList.isEmpty()) {
      log.warn("TERC import skipped: no valid records found.");
      return;
    }

    Year targetYear = retrieveYearFromRecord(recordsList.getFirst());
    NewerYearImportedException.throwIfAnyNewer("TERC", targetYear, tercYearRepository.findAllYearsOrdered());
    importYear(targetYear, recordsList);
    eventPublisher.publishEvent(new TercImportedEvent(targetYear));
  }

  private List<CSVRecord> parseRecords(Reader reader) throws IOException {
    return CSV_FORMAT.parse(reader)
        .stream()
        .filter(record -> record.size() >= MIN_RECORD_SIZE)
        .toList();
  }

  private void importYear(Year targetYear, List<CSVRecord> recordsList) {
    // Handle re-import for the same year
    if (tercYearRepository.existsById(targetYear)) {
      log.info("Re-importing year {}. Cleaning up previous changes for this year.", targetYear);
      Set<TercEntity> currentYearEntities = tercRepository.findByYearFrom(targetYear);
      tercRepository.deleteAll(currentYearEntities);

      Year prevYear = Year.of(targetYear.getValue() - 1);
      List<TercEntity> closedEntities = tercRepository.findByYearTo(prevYear);
      for (TercEntity closed : closedEntities) {
        closed.setYearTo(null);
      }
      tercRepository.saveAll(closedEntities);
    }

    List<Year> priorYears = tercYearRepository.findAllYearsOrdered().stream()
        .filter(y -> y.isBefore(targetYear))
        .toList();

    if (priorYears.isEmpty()) {
      log.info("Performing initial TERC import for year {}", targetYear);
      List<TercEntity> entitiesToSave = recordsList.stream()
          .map(record -> createTercEntityFromRecord(record, targetYear))
          .toList();
      tercRepository.saveAll(entitiesToSave);
    } else {
      Year latestPriorYear = priorYears.getLast();
      log.info("Applying delta changes for year {} based on prior year {}", targetYear, latestPriorYear);

      Map<TercCode, TercEntity> activeEntities = new HashMap<>();
      for (TercEntity entity : tercRepository.findActiveByYear(latestPriorYear)) {
        activeEntities.put(entity.getCode(), entity);
      }

      Year closeYear = Year.of(targetYear.getValue() - 1);
      List<TercEntity> entitiesToSave = new ArrayList<>();

      for (CSVRecord record : recordsList) {
        TercEntity incoming = createTercEntityFromRecord(record, targetYear);
        TercEntity existing = activeEntities.remove(incoming.getCode());

        if (existing == null) {
          entitiesToSave.add(incoming);
        } else if (isRecordChanged(existing, incoming)) {
          existing.setYearTo(closeYear);
          entitiesToSave.add(existing);
          entitiesToSave.add(incoming);
        }
      }

      for (TercEntity deleted : activeEntities.values()) {
        deleted.setYearTo(closeYear);
        entitiesToSave.add(deleted);
      }
      tercRepository.saveAll(entitiesToSave);
    }

    tercYearRepository.save(new TercYearEntity(targetYear));
    cacheEvictor.evict(
        CacheConfig.CACHE_VOIVODESHIPS,
        CacheConfig.CACHE_TERC_DETAILS,
        CacheConfig.CACHE_VOIVODESHIPS_BORDER,
        CacheConfig.CACHE_TERC_TREE,
        CacheConfig.CACHE_AUTOCOMPLETE,
        CacheConfig.CACHE_AI_QUERY,
        CacheConfig.CACHE_DATASETS
    );
    log.info("TERC import completed for year {}", targetYear);
  }

  private boolean isRecordChanged(TercEntity existing, TercEntity incoming) {
    return !Objects.equals(existing.getName(), incoming.getName())
        || !Objects.equals(existing.getType(), incoming.getType())
        || !Objects.equals(existing.getCategory(), incoming.getCategory())
        || !Objects.equals(existing.getVoivodeship(), incoming.getVoivodeship())
        || !Objects.equals(existing.getDistrict(), incoming.getDistrict())
        || !Objects.equals(existing.getCommunity(), incoming.getCommunity());
  }

  private Year retrieveYearFromRecord(CSVRecord record) {
    String date = getRecordValue(record, COL_STAN_NA);
    if (date.length() < 4) {
      throw new IllegalArgumentException("Cannot extract year from record: invalid STAN_NA value: " + date);
    }
    return Year.of(Integer.parseInt(date.substring(0, 4)));
  }

  private TercEntity createTercEntityFromRecord(CSVRecord record, Year year) {
    String woj = getRecordValue(record, COL_WOJ);
    String pow = getRecordValue(record, COL_POW);
    String gmi = getRecordValue(record, COL_GMI);
    String rodz = getRecordValue(record, COL_RODZ);
    String nazwa = getRecordValue(record, COL_NAZWA);
    String nazwaDod = getRecordValue(record, COL_NAZWA_DOD);

    TercEntity terc = new TercEntity();
    terc.setCode(new TercCode(woj + pow + gmi + rodz));
    terc.setYearFrom(year);
    terc.setYearTo(null);
    terc.setCategory(rodz.isBlank() ? null : rodz.strip().charAt(0));
    terc.setVoivodeship(woj);
    terc.setDistrict(getFieldOrNullIfBlank(pow));
    terc.setCommunity(getFieldOrNullIfBlank(gmi));
    terc.setName(nazwa);
    terc.setType(nazwaDod);
    return terc;
  }

  private String getRecordValue(CSVRecord record, String column) {
    if (record.isMapped(column)) {
      return Objects.toString(record.get(column), "");
    }
    String bomColumn = "\uFEFF" + column;
    if (record.isMapped(bomColumn)) {
      return Objects.toString(record.get(bomColumn), "");
    }
    return "";
  }

  private String getFieldOrNullIfBlank(String field) {
    return (field == null || field.isBlank()) ? null : field;
  }
}
