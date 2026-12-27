package pl.apiraszewski.app.teryt.dataset.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.dataset.domain.model.Dataset;
import pl.apiraszewski.app.teryt.dataset.domain.model.DatasetInfo;
import pl.apiraszewski.app.teryt.dataset.domain.model.repository.DatasetRepository;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheConfig;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Tells how current the served data is.
 */
@Service
@RequiredArgsConstructor
public class DatasetService {

  private final DatasetRepository repository;

  @Cacheable(CacheConfig.CACHE_DATASETS)
  @Transactional(readOnly = true)
  public List<DatasetInfo> findAll() {
    Map<Dataset, DatasetRepository.Version> versions = repository.findVersions();
    return Arrays.stream(Dataset.values()).map(dataset -> toInfo(dataset, versions.get(dataset))).toList();
  }

  private DatasetInfo toInfo(Dataset dataset, DatasetRepository.Version version) {
    DatasetRepository.State state = repository.findState(dataset);
    return new DatasetInfo(dataset.name(), dataset.getPolishName(), dataset.getSource(), dataset.getSourceUrl(),
        version == null ? null : version.sourceDate(), state.years(), state.records(),
        state.loadedAt() != null || version == null ? state.loadedAt() : version.updatedAt());
  }
}
