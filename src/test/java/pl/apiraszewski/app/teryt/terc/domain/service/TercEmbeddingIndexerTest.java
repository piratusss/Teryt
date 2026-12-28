package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.exception.ReindexInProgressException;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.TercReindexResult;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TercEmbeddingIndexerTest {

  @Mock
  private TercRepository tercRepository;

  @Mock
  private TercYearRepository tercYearRepository;

  @Mock
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Mock
  private EmbeddingModel embeddingModel;

  private ImportJobTracker jobTracker;
  private TercEmbeddingIndexer indexer;

  @BeforeEach
  void setUp() {
    jobTracker = new ImportJobTracker();
    Executor directExecutor = Runnable::run;
    indexer = new TercEmbeddingIndexer(
        tercRepository,
        tercYearRepository,
        tercEmbeddingRepository,
        embeddingModel,
        jobTracker,
        directExecutor
    );
  }

  @Test
  void buildDescriptionShouldFormatAllHierarchyLevelsRichly() {
    Map<String, String> voivodeships = Map.of("02", "dolnośląskie", "14", "mazowieckie");
    Map<String, String> districts = Map.of("0201", "bolesławiecki", "1465", "Warszawa");

    TercEntity voivodeship = entity("02", "02", null, null, "DOLNOŚLĄSKIE", "województwo");
    TercEntity powiat = entity("0201", "02", "01", null, "bolesławiecki", "powiat");
    TercEntity cityAsDistrict = entity("1465", "14", "65", null, "Warszawa", "miasto stołeczne, na prawach powiatu");
    TercEntity commune = entity("0201011", "02", "01", "01", "Bolesławiec", "gmina miejska");
    TercEntity dzielnica = entity("1465058", "14", "65", "05", "Mokotów", "dzielnica");

    assertEquals(
        "województwo dolnośląskie, kod TERC 02",
        indexer.buildDescription(voivodeship, voivodeships, districts)
    );
    assertEquals(
        "powiat bolesławiecki, województwo dolnośląskie, kod TERC 0201",
        indexer.buildDescription(powiat, voivodeships, districts)
    );
    assertEquals(
        "miasto stołeczne, na prawach powiatu Warszawa, województwo mazowieckie, kod TERC 1465",
        indexer.buildDescription(cityAsDistrict, voivodeships, districts)
    );
    assertEquals(
        "gmina miejska Bolesławiec, powiat bolesławiecki, województwo dolnośląskie, kod TERC 0201011",
        indexer.buildDescription(commune, voivodeships, districts)
    );
    assertEquals(
        "dzielnica Mokotów, powiat Warszawa, województwo mazowieckie, kod TERC 1465058",
        indexer.buildDescription(dzielnica, voivodeships, districts)
    );
  }

  @Test
  void buildDescriptionShouldGracefullyOmitMissingParents() {
    TercEntity orphanCommune = entity("9901011", "99", "01", "01", "Testowo", "gmina wiejska");

    assertEquals(
        "gmina wiejska Testowo, kod TERC 9901011",
        indexer.buildDescription(orphanCommune, Map.of(), Map.of())
    );
  }

  @Test
  void reindexShouldProcessInBatchesOf200AndUpsertEachBatch() {
    Year year = Year.of(2024);
    when(tercYearRepository.existsById(year)).thenReturn(true);

    TercEntity voivodeship = entity("02", "02", null, null, "DOLNOŚLĄSKIE", "województwo");
    TercEntity district = entity("0201", "02", "01", null, "bolesławiecki", "powiat");
    when(tercRepository.findVoivodeshipsByYear(year)).thenReturn(Set.of(voivodeship));
    when(tercRepository.findDistrictsByYear(year)).thenReturn(Set.of(district));

    List<TercEntity> page0Content = generateCommunes(200, 1);
    List<TercEntity> page1Content = generateCommunes(200, 201);
    List<TercEntity> page2Content = generateCommunes(50, 401);

    Page<TercEntity> page0 = new PageImpl<>(page0Content, PageRequest.of(0, 200), 450);
    Page<TercEntity> page1 = new PageImpl<>(page1Content, PageRequest.of(1, 200), 450);
    Page<TercEntity> page2 = new PageImpl<>(page2Content, PageRequest.of(2, 200), 450);

    when(tercRepository.findActiveByYear(year, PageRequest.of(0, 200))).thenReturn(page0);
    when(tercRepository.findActiveByYear(year, PageRequest.of(1, 200))).thenReturn(page1);
    when(tercRepository.findActiveByYear(year, PageRequest.of(2, 200))).thenReturn(page2);

    when(embeddingModel.embed(anyList())).thenAnswer(invocation -> {
      List<String> texts = invocation.getArgument(0);
      List<float[]> vectors = new ArrayList<>(texts.size());
      for (int i = 0; i < texts.size(); i++) {
        vectors.add(new float[]{1.0f, 0.0f});
      }
      return vectors;
    });
    when(tercEmbeddingRepository.upsertBatch(anyList())).thenAnswer(invocation ->
        ((List<?>) invocation.getArgument(0)).size());

    TercReindexResult result = indexer.reindex(Optional.of(year));

    assertEquals(2024, result.year());
    assertEquals(450, result.totalRecords());
    assertEquals(450, result.indexedRecords());
    assertEquals(3, result.batchesProcessed());
    assertFalse(indexer.isReindexInProgress());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<TercEmbeddingUpsert>> batchCaptor = ArgumentCaptor.forClass(List.class);
    verify(tercEmbeddingRepository, times(3)).upsertBatch(batchCaptor.capture());
    List<List<TercEmbeddingUpsert>> capturedBatches = batchCaptor.getAllValues();
    assertEquals(200, capturedBatches.get(0).size());
    assertEquals(200, capturedBatches.get(1).size());
    assertEquals(50, capturedBatches.get(2).size());
    assertTrue(capturedBatches.get(0).get(0).content().contains("powiat bolesławiecki, województwo dolnośląskie"));
  }

  @Test
  void reindexShouldUseLatestAvailableYearWhenYearNotSpecified() {
    when(tercYearRepository.existsById(any(Year.class))).thenReturn(false);
    when(tercYearRepository.findAllYearsOrdered()).thenReturn(List.of(Year.of(2021), Year.of(2024)));
    when(tercRepository.findVoivodeshipsByYear(Year.of(2024))).thenReturn(Set.of());
    when(tercRepository.findDistrictsByYear(Year.of(2024))).thenReturn(Set.of());
    when(tercRepository.findActiveByYear(eq(Year.of(2024)), eq(PageRequest.of(0, 200))))
        .thenReturn(Page.empty(PageRequest.of(0, 200)));

    TercReindexResult result = indexer.reindex(Optional.empty());

    assertEquals(2024, result.year());
    assertEquals(0, result.indexedRecords());
    assertEquals(0, result.batchesProcessed());
    verifyNoInteractions(embeddingModel);
    verifyNoInteractions(tercEmbeddingRepository);
  }

  @Test
  void reindexShouldThrowWhenRequestedYearDoesNotExist() {
    Year missingYear = Year.of(1999);
    when(tercYearRepository.existsById(missingYear)).thenReturn(false);

    assertThrows(YearDataNotExistsException.class, () -> indexer.reindex(Optional.of(missingYear)));
    assertFalse(indexer.isReindexInProgress());
  }

  @Test
  void startReindexAsyncShouldUpdateJobTrackerToCompleted() {
    Year year = Year.of(2024);
    when(tercYearRepository.existsById(year)).thenReturn(true);
    TercEntity voivodeship = entity("14", "14", null, null, "MAZOWIECKIE", "województwo");
    when(tercRepository.findVoivodeshipsByYear(year)).thenReturn(Set.of(voivodeship));
    when(tercRepository.findDistrictsByYear(year)).thenReturn(Set.of());
    when(tercRepository.findActiveByYear(year, PageRequest.of(0, 200)))
        .thenReturn(new PageImpl<>(List.of(voivodeship), PageRequest.of(0, 200), 1));
    when(embeddingModel.embed(anyList())).thenReturn(List.of(new float[]{0.5f, 0.5f}));

    ImportJobInfo job = indexer.startReindexAsync(Optional.of(year));

    assertNotNull(job.getJobId());
    ImportJobInfo status = indexer.getReindexStatus(job.getJobId()).orElseThrow();
    assertEquals(ImportJobInfo.ImportStatus.COMPLETED, status.getStatus());
    assertEquals(1, status.getProcessedRecords());
    assertEquals(1, status.getTotalRecords());
    assertFalse(indexer.isReindexInProgress());
  }

  @Test
  void startReindexAsyncShouldRejectConcurrentRunsWithConflictException() throws Exception {
    Year year = Year.of(2024);
    when(tercYearRepository.existsById(year)).thenReturn(true);

    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Executor asyncExecutor = Executors.newSingleThreadExecutor();
    TercEmbeddingIndexer concurrentIndexer = new TercEmbeddingIndexer(
        tercRepository, tercYearRepository, tercEmbeddingRepository, embeddingModel, jobTracker, asyncExecutor);

    when(tercRepository.findVoivodeshipsByYear(year)).thenAnswer(inv -> {
      started.countDown();
      assertTrue(release.await(5, TimeUnit.SECONDS));
      return Set.of();
    });
    when(tercRepository.findDistrictsByYear(year)).thenReturn(Set.of());
    when(tercRepository.findActiveByYear(year, PageRequest.of(0, 200)))
        .thenReturn(Page.empty(PageRequest.of(0, 200)));

    ImportJobInfo job = concurrentIndexer.startReindexAsync(Optional.of(year));
    assertTrue(started.await(5, TimeUnit.SECONDS));
    assertTrue(concurrentIndexer.isReindexInProgress());

    assertThrows(ReindexInProgressException.class, () -> concurrentIndexer.startReindexAsync(Optional.of(year)));
    assertThrows(ReindexInProgressException.class, () -> concurrentIndexer.reindex(Optional.of(year)));

    release.countDown();
    // Wait briefly for worker cleanup
    long deadline = System.currentTimeMillis() + 5000;
    while (concurrentIndexer.isReindexInProgress() && System.currentTimeMillis() < deadline) {
      Thread.sleep(20);
    }
    assertFalse(concurrentIndexer.isReindexInProgress());
    assertEquals(ImportJobInfo.ImportStatus.COMPLETED,
        concurrentIndexer.getReindexStatus(job.getJobId()).orElseThrow().getStatus());
  }

  /** An import that ends during reindexing changes records that the current run may have already read. */
  @Test
  void requestedReindexRunsAfterTheCurrentOne() {
    Year year = Year.of(2024);
    List<Runnable> queued = new ArrayList<>();
    TercEmbeddingIndexer queuedIndexer = new TercEmbeddingIndexer(
        tercRepository, tercYearRepository, tercEmbeddingRepository, embeddingModel, jobTracker, queued::add);
    when(tercRepository.findVoivodeshipsByYear(year)).thenReturn(Set.of());
    when(tercRepository.findDistrictsByYear(year)).thenReturn(Set.of());
    when(tercRepository.findActiveByYear(year, PageRequest.of(0, 200)))
        .thenReturn(Page.empty(PageRequest.of(0, 200)));

    queuedIndexer.requestReindex(year);
    queuedIndexer.requestReindex(year);
    queuedIndexer.requestReindex(year);
    assertEquals(1, queued.size());

    queued.getFirst().run();
    assertEquals(2, queued.size());

    queued.getLast().run();
    assertEquals(2, queued.size());
    assertFalse(queuedIndexer.isReindexInProgress());
  }

  @Test
  void reindexShouldFailFastWhenEmbeddingCountMismatchesBatchSize() {
    Year year = Year.of(2024);
    when(tercYearRepository.existsById(year)).thenReturn(true);
    TercEntity e1 = entity("02", "02", null, null, "DOLNOŚLĄSKIE", "województwo");
    TercEntity e2 = entity("14", "14", null, null, "MAZOWIECKIE", "województwo");
    when(tercRepository.findVoivodeshipsByYear(year)).thenReturn(Set.of(e1, e2));
    when(tercRepository.findDistrictsByYear(year)).thenReturn(Set.of());
    when(tercRepository.findActiveByYear(year, PageRequest.of(0, 200)))
        .thenReturn(new PageImpl<>(List.of(e1, e2), PageRequest.of(0, 200), 2));
    when(embeddingModel.embed(anyList())).thenReturn(List.of(new float[]{1.0f}));

    assertThrows(IllegalStateException.class, () -> indexer.reindex(Optional.of(year)));
    assertFalse(indexer.isReindexInProgress());
    verifyNoInteractions(tercEmbeddingRepository);
  }

  private static List<TercEntity> generateCommunes(int count, int startIndex) {
    List<TercEntity> list = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      int idx = startIndex + i;
      String code = String.format("0201%02d1", (idx % 90) + 1);
      list.add(entity(code, "02", "01", String.format("%02d", (idx % 90) + 1), "Gmina " + idx, "gmina wiejska"));
    }
    return list;
  }

  private static TercEntity entity(
      String code, String voivodeship, String district, String community, String name, String type
  ) {
    TercEntity entity = new TercEntity();
    entity.setId(UUID.randomUUID());
    entity.setCode(new TercCode(code));
    entity.setYearFrom(Year.of(2021));
    entity.setVoivodeship(voivodeship);
    entity.setDistrict(district);
    entity.setCommunity(community);
    entity.setName(name);
    entity.setType(type);
    return entity;
  }
}
