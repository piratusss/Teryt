package pl.apiraszewski.app.teryt.ulic.domain.service;

import org.apache.commons.csv.CSVRecord;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.common.service.RegisterCsvImporter;
import pl.apiraszewski.app.teryt.infrastructure.cache.AfterCommitCacheEvictor;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.entity.UlicYearEntity;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicRepository;
import pl.apiraszewski.app.teryt.ulic.domain.model.repository.UlicYearRepository;

import java.io.IOException;
import java.io.Reader;
import java.time.Year;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Imports ULIC files, see {@link RegisterCsvImporter}.
 */
@Service
public class UlicImportService extends RegisterCsvImporter<UlicEntity> {

  private final UlicRepository ulicRepository;
  private final UlicYearRepository ulicYearRepository;

  public UlicImportService(UlicRepository ulicRepository, UlicYearRepository ulicYearRepository, ImportJobTracker jobTracker,
      TransactionTemplate transactionTemplate, AfterCommitCacheEvictor cacheEvictor) {
    super("ULIC", jobTracker, transactionTemplate, cacheEvictor, CacheConfig.CACHE_ULIC_STREETS, CacheConfig.CACHE_AUTOCOMPLETE,
        CacheConfig.CACHE_DATASETS, CacheConfig.CACHE_AI_QUERY);
    this.ulicRepository = ulicRepository;
    this.ulicYearRepository = ulicYearRepository;
  }

  @Transactional(rollbackFor = Exception.class)
  public void importUlic(MultipartFile file) throws IOException {
    importFile(file);
  }

  @Transactional(rollbackFor = Exception.class)
  public void importUlic(Reader reader) throws IOException {
    importRecords(reader, null);
  }

  /** Runs in the background; the job tracker holds its status. */
  @Async("importTaskExecutor")
  public CompletableFuture<UUID> importUlicAsync(byte[] fileBytes, UUID jobId) {
    importForJob(fileBytes, jobId);
    return CompletableFuture.completedFuture(jobId);
  }

  @Override
  protected List<Year> findImportedYears() {
    return ulicYearRepository.findAllYearsOrdered();
  }

  @Override
  protected void saveImportedYear(Year year) {
    ulicYearRepository.save(new UlicYearEntity(year));
  }

  @Override
  protected Collection<UlicEntity> findActiveByYear(Year year) {
    return ulicRepository.findActiveByYear(year);
  }

  @Override
  protected Collection<UlicEntity> findByYearFrom(Year year) {
    return ulicRepository.findByYearFrom(year);
  }

  @Override
  protected List<UlicEntity> findByYearTo(Year year) {
    return ulicRepository.findByYearTo(year);
  }

  @Override
  protected void deleteAll(Collection<UlicEntity> records) {
    ulicRepository.deleteAll(records);
  }

  @Override
  protected String keyOf(UlicEntity entity) {
    return entity.getSym() + "_" + entity.getSymUl();
  }

  @Override
  protected boolean isChanged(UlicEntity existing, UlicEntity incoming) {
    return !Objects.equals(existing.getName1(), incoming.getName1())
        || !Objects.equals(blankToNull(existing.getName2()), blankToNull(incoming.getName2()))
        || !Objects.equals(existing.getType(), incoming.getType())
        || !Objects.equals(existing.getCode(), incoming.getCode())
        || !Objects.equals(existing.getCategory(), incoming.getCategory())
        || !Objects.equals(existing.getVoivodeship(), incoming.getVoivodeship())
        || !Objects.equals(existing.getDistrict(), incoming.getDistrict())
        || !Objects.equals(existing.getCommunity(), incoming.getCommunity());
  }

  /** Records loaded by SQL migrations have an empty second name where this importer stores null. */
  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  @Override
  protected UlicEntity toEntity(CSVRecord record, Year year) {
    String woj = voivodeshipOf(record);
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ_GMI");
    String sym = record.get("SYM");
    String symUl = record.get("SYM_UL");
    String cecha = record.get("CECHA");
    String nazwa1 = record.get("NAZWA_1");
    String nazwa2 = record.get("NAZWA_2");

    UlicEntity ulic = new UlicEntity();
    ulic.setSym(sym);
    ulic.setSymUl(symUl);
    ulic.setYearFrom(year);
    ulic.setYearTo(null);
    ulic.setCategory(firstCharacter(rodz));
    ulic.setVoivodeship(woj);
    ulic.setDistrict(pow);
    ulic.setCommunity(gmi);
    ulic.setName1(nazwa1);
    ulic.setName2(blankToNull(nazwa2));
    ulic.setType(cecha);
    ulic.setCode(woj + pow + gmi + (rodz != null ? rodz : ""));
    return ulic;
  }
}
