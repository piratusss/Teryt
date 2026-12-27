package pl.apiraszewski.app.teryt.simc.domain.service;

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
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.entity.SimcYearEntity;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcRepository;
import pl.apiraszewski.app.teryt.simc.domain.model.repository.SimcYearRepository;

import java.io.IOException;
import java.io.Reader;
import java.time.Year;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Imports SIMC files, see {@link RegisterCsvImporter}.
 */
@Service
public class SimcImportService extends RegisterCsvImporter<SimcEntity> {

  private final SimcRepository simcRepository;
  private final SimcYearRepository simcYearRepository;

  public SimcImportService(SimcRepository simcRepository, SimcYearRepository simcYearRepository, ImportJobTracker jobTracker,
      TransactionTemplate transactionTemplate, AfterCommitCacheEvictor cacheEvictor) {
    super("SIMC", jobTracker, transactionTemplate, cacheEvictor, CacheConfig.CACHE_SIMC_CITIES, CacheConfig.CACHE_AUTOCOMPLETE,
        CacheConfig.CACHE_DATASETS, CacheConfig.CACHE_AI_QUERY);
    this.simcRepository = simcRepository;
    this.simcYearRepository = simcYearRepository;
  }

  @Transactional(rollbackFor = Exception.class)
  public void importSimc(MultipartFile file) throws IOException {
    importFile(file);
  }

  @Transactional(rollbackFor = Exception.class)
  public void importSimc(Reader reader) throws IOException {
    importRecords(reader, null);
  }

  /** Runs in the background; the job tracker holds its status. */
  @Async("importTaskExecutor")
  public CompletableFuture<UUID> importSimcAsync(byte[] fileBytes, UUID jobId) {
    importForJob(fileBytes, jobId);
    return CompletableFuture.completedFuture(jobId);
  }

  @Override
  protected List<Year> findImportedYears() {
    return simcYearRepository.findAllYearsOrdered();
  }

  @Override
  protected void saveImportedYear(Year year) {
    simcYearRepository.save(new SimcYearEntity(year));
  }

  @Override
  protected Collection<SimcEntity> findActiveByYear(Year year) {
    return simcRepository.findActiveByYear(year);
  }

  @Override
  protected Collection<SimcEntity> findByYearFrom(Year year) {
    return simcRepository.findByYearFrom(year);
  }

  @Override
  protected List<SimcEntity> findByYearTo(Year year) {
    return simcRepository.findByYearTo(year);
  }

  @Override
  protected void deleteAll(Collection<SimcEntity> records) {
    simcRepository.deleteAll(records);
  }

  @Override
  protected String keyOf(SimcEntity entity) {
    return entity.getSymbol() + "_" + entity.getSymbolPod();
  }

  @Override
  protected boolean isChanged(SimcEntity existing, SimcEntity incoming) {
    return !Objects.equals(existing.getName(), incoming.getName())
        || !Objects.equals(existing.getCode(), incoming.getCode())
        || !Objects.equals(existing.getCategory(), incoming.getCategory())
        || !Objects.equals(existing.getRm(), incoming.getRm())
        || !Objects.equals(existing.getMz(), incoming.getMz())
        || !Objects.equals(existing.getVoivodeship(), incoming.getVoivodeship())
        || !Objects.equals(existing.getDistrict(), incoming.getDistrict())
        || !Objects.equals(existing.getCommunity(), incoming.getCommunity());
  }

  @Override
  protected SimcEntity toEntity(CSVRecord record, Year year) {
    String woj = voivodeshipOf(record);
    String pow = record.get("POW");
    String gmi = record.get("GMI");
    String rodz = record.get("RODZ_GMI");
    String rm = record.get("RM");
    String mz = record.get("MZ");
    String nazwa = record.get("NAZWA");
    String sym = record.get("SYM");
    String symPod = record.get("SYMPOD");

    SimcEntity simc = new SimcEntity();
    simc.setSymbol(sym);
    simc.setSymbolPod(symPod);
    simc.setYearFrom(year);
    simc.setYearTo(null);
    simc.setCategory(firstCharacter(rodz));
    simc.setVoivodeship(woj);
    simc.setDistrict(pow);
    simc.setCommunity(gmi);
    simc.setName(nazwa);
    simc.setRm(rm);
    simc.setMz(firstCharacter(mz));
    simc.setCode(woj + pow + gmi + (rodz != null ? rodz : ""));
    return simc;
  }
}
