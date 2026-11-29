package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercYearEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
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
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * This class handles importing TERC data into the database applying delta changes per year.
 */
@AllArgsConstructor
@Service
@Slf4j
@Transactional(rollbackFor = Exception.class)
public class TercImportService {

  private final TercRepository tercRepository;
  private final TercYearRepository tercYearRepository;

  /**
   * Imports Terc data from a CSV file into the database.
   *
   * @param file The CSV file to import.
   * @throws IOException If an I/O error occurs.
   */
  public void importTerc(MultipartFile file) throws IOException {
    InputStream inputStream = file.getInputStream();
    BufferedReader fileReader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
    importTerc(fileReader);
  }

  /**
   * Imports all Terc data CSV files from classpath (/csv/terc/TERC_Urzedowy_*.csv) in chronological order.
   *
   * @throws IOException If an I/O error occurs.
   */
  public void importAllTerc() throws IOException {
    PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    Resource[] resources = resolver.getResources("classpath*:/csv/terc/TERC_Urzedowy_*.csv");
    Arrays.sort(resources, Comparator.comparing(Resource::getFilename));
    log.info("Found {} TERC CSV files to import", resources.length);
    for (Resource resource : resources) {
      log.info("Importing TERC file: {}", resource.getFilename());
      try (Reader in = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
        importTerc(in);
      }
    }
  }

  /**
   * Cleans all TERC and TERC year records and re-imports all CSV files from scratch.
   *
   * @throws IOException If an I/O error occurs.
   */
  @Caching(evict = {
      @CacheEvict(value = CacheConfig.CACHE_VOIVODESHIPS, allEntries = true),
      @CacheEvict(value = CacheConfig.CACHE_TERC_DETAILS, allEntries = true),
      @CacheEvict(value = CacheConfig.CACHE_VOIVODESHIPS_BORDER, allEntries = true)
  })
  public void reimportAllTerc() throws IOException {
    log.info("Cleaning up all TERC data before full re-import");
    tercRepository.deleteAllInBatch();
    tercYearRepository.deleteAllInBatch();
    importAllTerc();
  }

  /**
   * Imports all available TERC data from default CSV files into the database.
   *
   * @throws IOException If an I/O error occurs.
   */
  public void importTerc() throws IOException {
    importAllTerc();
  }

  /**
   * Imports Terc data from a CSV file into the database, storing delta changes per year.
   *
   * @param reader The reader for the CSV file to be imported.
   * @throws IOException if an I/O error occurs while reading the CSV file.
   */
  @Caching(evict = {
      @CacheEvict(value = CacheConfig.CACHE_VOIVODESHIPS, allEntries = true),
      @CacheEvict(value = CacheConfig.CACHE_TERC_DETAILS, allEntries = true),
      @CacheEvict(value = CacheConfig.CACHE_VOIVODESHIPS_BORDER, allEntries = true)
  })
  public void importTerc(Reader reader) throws IOException {
    Iterable<CSVRecord> records = CSVFormat.newFormat(';').withFirstRecordAsHeader().parse(reader);
    List<CSVRecord> recordsList =
        StreamSupport.stream(records.spliterator(), false)
            .filter(record -> record.size() >= 7)
            .collect(Collectors.toList());

    if (recordsList.isEmpty()) {
      return;
    }

    Year targetYear = retrieveYearFromRecord(recordsList.get(0));

    // Handle re-import for the same year
    if (tercYearRepository.existsById(targetYear)) {
      log.info("Re-importing year {}. Cleaning up previous changes for this year.", targetYear);
      Set<TercEntity> currentYearEntities = tercRepository.findByYearFrom(targetYear);
      tercRepository.deleteAll(currentYearEntities);

      Year prevYear = Year.of(targetYear.getValue() - 1);
      List<TercEntity> closedEntities = tercRepository.findAll().stream()
          .filter(e -> Objects.equals(e.getYearTo(), prevYear))
          .collect(Collectors.toList());
      for (TercEntity closed : closedEntities) {
        closed.setYearTo(null);
      }
      tercRepository.saveAll(closedEntities);
    }

    List<Year> priorYears = tercYearRepository.findAllYearsOrdered().stream()
        .filter(y -> y.isBefore(targetYear))
        .collect(Collectors.toList());

    if (priorYears.isEmpty()) {
      log.info("Performing initial TERC import for year {}", targetYear);
      List<TercEntity> entitiesToSave = new ArrayList<>(recordsList.size());
      for (CSVRecord record : recordsList) {
        TercEntity terc = createTercEntityFromRecord(record, targetYear);
        entitiesToSave.add(terc);
      }
      tercRepository.saveAll(entitiesToSave);
    } else {
      Year latestPriorYear = priorYears.get(priorYears.size() - 1);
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
    String date = record.get("STAN_NA");
    return Year.of(Integer.valueOf(date.substring(0, 4)));
  }

  private TercEntity createTercEntityFromRecord(CSVRecord record, Year year) {
    String woj = record.isMapped("\uFEFFWOJ") ? record.get("\uFEFFWOJ") : (record.isMapped("WOJ") ? record.get("WOJ") : "");
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ");
    String nazwa = record.get("NAZWA");
    String nazwa_dod = record.get("NAZWA_DOD");

    TercEntity terc = new TercEntity();
    terc.setCode(new TercCode(woj + pow + gmi + rodz));
    terc.setYearFrom(year);
    terc.setYearTo(null);
    terc.setCategory((rodz == null || rodz.isBlank()) ? null : rodz.charAt(0));
    terc.setVoivodeship(woj);
    terc.setDistrict(getFieldOrNullIfBlank(pow));
    terc.setCommunity(getFieldOrNullIfBlank(gmi));
    terc.setName(nazwa);
    terc.setType(nazwa_dod);
    return terc;
  }

  private String getFieldOrNullIfBlank(String field) {
    return (field == null || field.isBlank()) ? null : field;
  }
}
