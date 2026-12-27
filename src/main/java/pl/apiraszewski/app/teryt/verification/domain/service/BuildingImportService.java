package pl.apiraszewski.app.teryt.verification.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pl.apiraszewski.app.teryt.infrastructure.cache.AfterCommitCacheEvictor;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;
import pl.apiraszewski.app.teryt.infrastructure.exception.BuildingImportException;
import pl.apiraszewski.app.teryt.verification.domain.model.BuildingImportReport;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository;
import pl.apiraszewski.app.teryt.verification.domain.model.repository.BuildingImportRepository.StreetCount;

import javax.xml.stream.XMLStreamException;
import java.io.InputStream;
import java.util.List;

/**
 * Replaces the addresses of one voivodeship with the content of a PRG file, in one transaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BuildingImportService {

  /** A higher share of rejected addresses, or of addresses with an unknown street, means that the file does not fit the loaded registers. */
  static final double MAX_REJECTED_RATIO = 0.01;
  /** Below this size a few rejected addresses would exceed the ratio, so only "nothing loaded" is checked. */
  private static final int MIN_ADDRESSES_FOR_RATIO = 1000;

  private final PrgAddressReader reader;
  private final BuildingImportRepository repository;
  private final TransactionTemplate transactionTemplate;
  private final AfterCommitCacheEvictor cacheEvictor;

  /**
   * @throws BuildingImportException when the file is damaged or does not fit the registers; the previous addresses stay
   */
  public BuildingImportReport importVoivodeship(String voivodeship, String sourceFile, InputStream gml) {
    return transactionTemplate.execute(status -> {
      int read = repository.stage(consumer -> {
        try {
          reader.read(gml, consumer);
        } catch (XMLStreamException | IllegalStateException e) {
          throw new BuildingImportException("PRG file of voivodeship " + voivodeship + " is damaged: " + e.getMessage(), e);
        }
      });
      repository.deleteVoivodeship(voivodeship);
      int loaded = repository.loadStaged();
      int rejected = read - loaded;
      if (loaded == 0 || rejected < 0 || (read >= MIN_ADDRESSES_FOR_RATIO && rejected > read * MAX_REJECTED_RATIO)) {
        throw new BuildingImportException("Voivodeship %s: %d of %d addresses rejected, previous data kept"
            .formatted(voivodeship, rejected, read));
      }
      StreetCount streets = repository.countStreets(voivodeship);
      boolean noneKnown = streets.onStreet() > 0 && streets.unknown() == streets.onStreet();
      if (noneKnown || (streets.onStreet() >= MIN_ADDRESSES_FOR_RATIO && streets.unknown() > streets.onStreet() * MAX_REJECTED_RATIO)) {
        throw new BuildingImportException("Voivodeship %s: %d of %d addresses have a street unknown to ULIC, previous data kept"
            .formatted(voivodeship, streets.unknown(), streets.onStreet()));
      }
      repository.saveReport(voivodeship, sourceFile, loaded, rejected, streets.unknown());
      cacheEvictor.evict(CacheConfig.CACHE_DATASETS, CacheConfig.CACHE_AI_QUERY);
      log.info("PRG import of voivodeship {}: {} addresses loaded, {} rejected, {} with an unknown street",
          voivodeship, loaded, rejected, streets.unknown());
      return repository.findReports().stream()
          .filter(report -> report.voivodeship().equals(voivodeship))
          .findFirst()
          .orElseThrow();
    });
  }

  /** Latest import of every voivodeship. */
  public List<BuildingImportReport> getReports() {
    return repository.findReports();
  }
}
