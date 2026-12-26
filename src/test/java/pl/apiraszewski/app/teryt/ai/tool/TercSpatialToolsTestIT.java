package pl.apiraszewski.app.teryt.ai.tool;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.ai.tool.model.TercAdjacentUnitDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercAdjacentUnitsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercNearbyUnitDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercSemanticCandidate;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitDetailsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitsInRadiusDto;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercEmbeddingUpsert;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;

import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TercSpatialToolsTestIT extends BaseIT {

  private static final int DIMENSIONS = 1024;

  @Autowired
  private TercSpatialTools tercSpatialTools;

  @Autowired
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Autowired
  private TercRepository tercRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @MockitoBean
  private EmbeddingModel embeddingModel;

  @Test
  void searchTercSemanticShouldReturnTop5CandidatesWithVoivodeshipFromPgvector() {
    List<String> codes = List.of("1465011", "1261011", "0264011", "0201011", "0206011", "1418043");
    List<TercEmbeddingUpsert> upserts = new java.util.ArrayList<>();
    for (int i = 0; i < codes.size(); i++) {
      TercEntity entity = tercRepository.findByCodeAndYear(new TercCode(codes.get(i)), Year.of(2021)).orElseThrow();
      float[] vec = new float[DIMENSIONS];
      vec[0] = 1.0f - (i * 0.15f);
      vec[i + 1] = 0.2f;
      upserts.add(new TercEmbeddingUpsert(
          entity.getCode().code(),
          entity.getId(),
          entity.getType() + " " + entity.getName() + ", kod TERC " + entity.getCode(),
          vec
      ));
    }
    tercEmbeddingRepository.upsertBatch(upserts);

    float[] queryVec = new float[DIMENSIONS];
    queryVec[0] = 1.0f;
    when(embeddingModel.embed("Warszawa stolica")).thenReturn(queryVec);

    List<TercSemanticCandidate> candidates = tercSpatialTools.searchTercSemantic("Warszawa stolica");

    assertEquals(5, candidates.size());
    assertEquals("1465011", candidates.get(0).tercCode());
    assertEquals("Warszawa", candidates.get(0).name());
    assertEquals("mazowieckie", candidates.get(0).voivodeship());
    assertTrue(candidates.get(0).score() > candidates.get(1).score());
  }

  @Test
  void searchTercSemanticShouldFindExactAndRarePolishNamesWithoutDiacriticsViaPgTrgmUnaccent() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    TercEntity krakow = tercRepository.findByCodeAndYear(new TercCode("1261011"), Year.of(2021)).orElseThrow();

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Warszawa", unitVector(0)),
        new TercEmbeddingUpsert(krakow.getCode().code(), krakow.getId(), "Kraków", unitVector(1))
    ));

    // Orthogonal query vector so semantic similarity is 0.0 -> lexical pg_trgm + unaccent must find exact rare names
    float[] orthogonalQueryVec = unitVector(10);
    when(embeddingModel.embed("Zolynia")).thenReturn(orthogonalQueryVec);
    when(embeddingModel.embed("Msciwojow")).thenReturn(orthogonalQueryVec);
    when(embeddingModel.embed("Swietochlowice")).thenReturn(orthogonalQueryVec);

    List<TercSemanticCandidate> zolyniaCandidates = tercSpatialTools.searchTercSemantic("Zolynia");
    assertFalse(zolyniaCandidates.isEmpty());
    assertEquals("1810072", zolyniaCandidates.get(0).tercCode());
    assertEquals("Żołynia", zolyniaCandidates.get(0).name());
    assertEquals("gmina wiejska", zolyniaCandidates.get(0).type());
    assertEquals("podkarpackie", zolyniaCandidates.get(0).voivodeship());
    assertEquals(0.016393, zolyniaCandidates.get(0).score(), 1e-6);

    List<TercSemanticCandidate> msciwojowCandidates = tercSpatialTools.searchTercSemantic("Msciwojow");
    assertFalse(msciwojowCandidates.isEmpty());
    assertEquals("0205042", msciwojowCandidates.get(0).tercCode());
    assertEquals("Mściwojów", msciwojowCandidates.get(0).name());
    assertEquals("dolnośląskie", msciwojowCandidates.get(0).voivodeship());

    List<TercSemanticCandidate> swietochlowiceCandidates = tercSpatialTools.searchTercSemantic("Swietochlowice");
    assertFalse(swietochlowiceCandidates.isEmpty());
    assertTrue(
        swietochlowiceCandidates.stream().anyMatch(c -> "2476011".equals(c.tercCode()) && "Świętochłowice".equals(c.name())),
        "Expected Świętochłowice (2476011) in top hybrid candidates"
    );
  }

  @Test
  void searchTercSemanticShouldFindDescriptiveAndTypoQueriesViaPgvector() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    TercEntity krakow = tercRepository.findByCodeAndYear(new TercCode("1261011"), Year.of(2021)).orElseThrow();
    TercEntity wroclaw = tercRepository.findByCodeAndYear(new TercCode("0264011"), Year.of(2021)).orElseThrow();

    tercEmbeddingRepository.upsertBatch(List.of(
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "gmina miejska Warszawa, mazowieckie", unitVector(0)),
        new TercEmbeddingUpsert(krakow.getCode().code(), krakow.getId(), "gmina miejska Kraków, małopolskie", unitVector(1)),
        new TercEmbeddingUpsert(wroclaw.getCode().code(), wroclaw.getId(), "gmina miejska Wrocław, dolnośląskie", unitVector(2))
    ));

    // Descriptive query with no trigram overlap against "Warszawa" -> pgvector resolves it
    String descriptiveQuery = "największe miasto nad Wisłą i stolica Polski";
    when(embeddingModel.embed(descriptiveQuery)).thenReturn(unitVector(0));

    List<TercSemanticCandidate> descriptiveResult = tercSpatialTools.searchTercSemantic(descriptiveQuery);
    assertFalse(descriptiveResult.isEmpty());
    assertEquals("1465011", descriptiveResult.get(0).tercCode());
    assertEquals("Warszawa", descriptiveResult.get(0).name());
    assertEquals("mazowieckie", descriptiveResult.get(0).voivodeship());
    assertEquals(0.016393, descriptiveResult.get(0).score(), 1e-6);

    // Heavy typo query with no trigram match against "Kraków" -> pgvector resolves it
    String typoQuery = "Krkww dwna stolca";
    when(embeddingModel.embed(typoQuery)).thenReturn(unitVector(1));

    List<TercSemanticCandidate> typoResult = tercSpatialTools.searchTercSemantic(typoQuery);
    assertFalse(typoResult.isEmpty());
    assertEquals("1261011", typoResult.get(0).tercCode());
    assertEquals("Kraków", typoResult.get(0).name());
    assertEquals("małopolskie", typoResult.get(0).voivodeship());
    assertEquals(0.016393, typoResult.get(0).score(), 1e-6);
  }

  @Test
  void searchTercSemanticShouldCombineSemanticAndLexicalRankingsUsingRrf() {
    TercEntity warszawa = tercRepository.findByCodeAndYear(new TercCode("1465011"), Year.of(2021)).orElseThrow();
    TercEntity zolynia = tercRepository.findByCodeAndYear(new TercCode("1810072"), Year.of(2021)).orElseThrow();
    TercEntity krakow = tercRepository.findByCodeAndYear(new TercCode("1261011"), Year.of(2021)).orElseThrow();

    float[] queryVec = unitVector(0);
    float[] zolyniaSemanticSecondVec = new float[DIMENSIONS];
    zolyniaSemanticSecondVec[0] = 0.6f;
    zolyniaSemanticSecondVec[1] = 0.8f; // cosine similarity = 0.6 -> semantic rank 2

    tercEmbeddingRepository.upsertBatch(List.of(
        // Warszawa is semantic rank 1 (sim=1.0), but does not match "Zolynia" lexically
        new TercEmbeddingUpsert(warszawa.getCode().code(), warszawa.getId(), "Warszawa", queryVec),
        // Żołynia is semantic rank 2 (sim=0.6) AND lexical rank 1 (sim=1.0) -> RRF boosts it to #1
        new TercEmbeddingUpsert(zolynia.getCode().code(), zolynia.getId(), "Żołynia", zolyniaSemanticSecondVec),
        // Kraków is semantic rank 3 (sim=0.0), no lexical match
        new TercEmbeddingUpsert(krakow.getCode().code(), krakow.getId(), "Kraków", unitVector(2))
    ));

    when(embeddingModel.embed("Zolynia")).thenReturn(queryVec);

    List<TercSemanticCandidate> candidates = tercSpatialTools.searchTercSemantic("Zolynia");

    assertTrue(candidates.size() >= 3);
    // #1 Żołynia: 1/(60+2) + 1/(60+1) = 0.03252247 -> rounded 0.032522
    assertEquals("1810072", candidates.get(0).tercCode());
    assertEquals("Żołynia", candidates.get(0).name());
    assertEquals("podkarpackie", candidates.get(0).voivodeship());
    assertEquals(0.032522, candidates.get(0).score(), 1e-6);

    // #2 Warszawa: 1/(60+1) = 0.01639344 -> rounded 0.016393
    assertEquals("1465011", candidates.get(1).tercCode());
    assertEquals("Warszawa", candidates.get(1).name());
    assertEquals(0.016393, candidates.get(1).score(), 1e-6);

    // #3 Kraków: 1/(60+3) = 0.01587302 -> rounded 0.015873
    assertEquals("1261011", candidates.get(2).tercCode());
    assertEquals(0.015873, candidates.get(2).score(), 1e-6);

    assertTrue(candidates.get(0).score() > candidates.get(1).score());
    assertTrue(candidates.get(1).score() > candidates.get(2).score());
  }

  private static float[] unitVector(int hotIndex) {
    float[] vec = new float[DIMENSIONS];
    vec[hotIndex] = 1.0f;
    return vec;
  }

  @Test
  void getUnitDetailsShouldReturnPostGisCentroidAcrossAllAdministrativeLevels() {
    TercUnitDetailsDto mazowieckie = tercSpatialTools.getUnitDetails("14");
    assertEquals("14", mazowieckie.tercCode());
    assertEquals("województwo", mazowieckie.level());
    assertEquals("mazowieckie", mazowieckie.voivodeship());
    assertNull(mazowieckie.district());
    assertNotNull(mazowieckie.centroidLat());
    assertNotNull(mazowieckie.centroidLon());
    assertTrue(mazowieckie.centroidLat() > 51.0 && mazowieckie.centroidLat() < 53.5);
    assertTrue(mazowieckie.centroidLon() > 19.0 && mazowieckie.centroidLon() < 23.0);
    assertTrue(mazowieckie.areaKm2() > 30_000.0 && mazowieckie.areaKm2() < 40_000.0);

    // City with powiat rights (border stored under 1465011)
    TercUnitDetailsDto warszawaPowiat = tercSpatialTools.getUnitDetails("1465");
    assertEquals("1465", warszawaPowiat.tercCode());
    assertEquals("Warszawa", warszawaPowiat.name());
    assertEquals("powiat", warszawaPowiat.level());
    assertEquals("mazowieckie", warszawaPowiat.voivodeship());
    assertNotNull(warszawaPowiat.centroidLat());
    assertTrue(warszawaPowiat.centroidLat() > 52.0 && warszawaPowiat.centroidLat() < 52.4);
    assertTrue(warszawaPowiat.centroidLon() > 20.8 && warszawaPowiat.centroidLon() < 21.3);
    assertTrue(warszawaPowiat.areaKm2() > 450.0 && warszawaPowiat.areaKm2() < 600.0);

    // Commune with parent district & voivodeship
    TercUnitDetailsDto boleslawiec = tercSpatialTools.getUnitDetails("0201011");
    assertEquals("0201011", boleslawiec.tercCode());
    assertEquals("Bolesławiec", boleslawiec.name());
    assertEquals("gmina", boleslawiec.level());
    assertEquals("dolnośląskie", boleslawiec.voivodeship());
    assertEquals("bolesławiecki", boleslawiec.district());
    assertNotNull(boleslawiec.centroidLat());
    assertNotNull(boleslawiec.areaKm2());

    // Dzielnica without its own row in border -> administrative data still returned cleanly
    TercUnitDetailsDto mokotow = tercSpatialTools.getUnitDetails("1465058");
    assertEquals("1465058", mokotow.tercCode());
    assertEquals("Mokotów", mokotow.name());
    assertEquals("Warszawa", mokotow.district());
    assertNull(mokotow.centroidLat());
    assertNull(mokotow.centroidLon());
  }

  @Test
  void getUnitDetailsShouldPreferNewestOfficialAreaAndPopulation() {
    String insert = "INSERT INTO terc_statistics (terc_code, year, area_m2, population) VALUES (?, ?, ?, ?)";
    jdbcTemplate.update(insert, "1465", 2025, 517_000_000L, 1_863_000);
    jdbcTemplate.update(insert, "1465", 2026, 517_204_000L, 1_866_729);
    jdbcTemplate.update(insert, "1465058", 2026, 35_420_000L, 228_098);

    TercUnitDetailsDto warszawa = tercSpatialTools.getUnitDetails("1465");
    assertEquals(517.2, warszawa.areaKm2());
    assertEquals(1_866_729, warszawa.population());

    // no border of its own, but official data
    TercUnitDetailsDto mokotow = tercSpatialTools.getUnitDetails("1465058");
    assertEquals(35.42, mokotow.areaKm2());
    assertEquals(228_098, mokotow.population());

    TercUnitDetailsDto withoutStatistics = tercSpatialTools.getUnitDetails("0201011");
    assertNotNull(withoutStatistics.areaKm2());
    assertNull(withoutStatistics.population());
  }

  @Test
  void findUnitsInRadiusShouldUsePostGisStDWithinAndEnforceLimit50AndMaxRadius() {
    TercUnitsInRadiusDto within20Km = tercSpatialTools.findUnitsInRadius("1465011", 20.0);

    assertEquals("1465011", within20Km.sourceTercCode());
    assertEquals("gmina", within20Km.level());
    assertEquals(20.0, within20Km.radiusKm());
    assertEquals(50, within20Km.maxLimit());
    assertFalse(within20Km.units().isEmpty());
    assertTrue(within20Km.count() <= 50);

    double previousDist = -1.0;
    for (TercNearbyUnitDto unit : within20Km.units()) {
      assertEquals(7, unit.tercCode().length(), "Should only return same-level commune codes");
      assertFalse("1465011".equals(unit.tercCode()), "Must exclude source unit itself");
      assertTrue(unit.distanceKm() >= previousDist, "Results must be ordered by ascending distance");
      assertTrue(unit.distanceKm() <= 20.05, "Distance must be within requested radius");
      previousDist = unit.distanceKm();
    }

    // At 100 km around Warsaw there are well over 50 communes -> hard LIMIT 50 must cap results
    TercUnitsInRadiusDto within100Km = tercSpatialTools.findUnitsInRadius("1465011", 100.0);
    assertEquals(50, within100Km.count());
    assertEquals(50, within100Km.units().size());

    // Exceeding 100 km must be rejected
    assertThrows(IllegalArgumentException.class, () -> tercSpatialTools.findUnitsInRadius("1465011", 100.5));
  }

  @Test
  void findAdjacentUnitsShouldReturnSameLevelNeighborsForVoivodeshipDistrictAndCommune() {
    // 1. Voivodeship level: Mazowieckie (14) borders 6 voivodeships
    TercAdjacentUnitsDto mazowieckieNeighbors = tercSpatialTools.findAdjacentUnits("14");
    assertEquals("województwo", mazowieckieNeighbors.level());
    Set<String> voivodeshipCodes = mazowieckieNeighbors.adjacentUnits().stream()
        .map(TercAdjacentUnitDto::tercCode)
        .collect(Collectors.toSet());
    assertEquals(Set.of("04", "06", "10", "20", "26", "28"), voivodeshipCodes);

    // 2. District level: Warszawa (1465, miasto na prawach powiatu) borders surrounding powiats
    TercAdjacentUnitsDto warszawaDistrictNeighbors = tercSpatialTools.findAdjacentUnits("1465");
    assertEquals("powiat", warszawaDistrictNeighbors.level());
    Set<String> warszawaPowiatNeighborCodes = warszawaDistrictNeighbors.adjacentUnits().stream()
        .map(TercAdjacentUnitDto::tercCode)
        .collect(Collectors.toSet());
    assertTrue(warszawaPowiatNeighborCodes.stream().allMatch(c -> c.length() == 4));
    assertTrue(warszawaPowiatNeighborCodes.contains("1418"), "Warszawa should border powiat piaseczyński (1418)");
    assertTrue(warszawaPowiatNeighborCodes.contains("1421"), "Warszawa should border powiat pruszkowski (1421)");
    assertTrue(warszawaPowiatNeighborCodes.contains("1432"), "Warszawa should border powiat warszawski zachodni (1432)");

    // Symmetry: powiat piaseczyński (1418) should list Warszawa (1465) as adjacent district
    TercAdjacentUnitsDto piaseczynskiNeighbors = tercSpatialTools.findAdjacentUnits("1418");
    Set<String> piaseczynskiNeighborCodes = piaseczynskiNeighbors.adjacentUnits().stream()
        .map(TercAdjacentUnitDto::tercCode)
        .collect(Collectors.toSet());
    assertTrue(piaseczynskiNeighborCodes.contains("1465"), "Powiat piaseczyński should border Warszawa (1465)");

    // 3. Commune level: gmina miejska Bolesławiec (0201011) is surrounded by gmina wiejska Bolesławiec (0201022)
    TercAdjacentUnitsDto boleslawiecNeighbors = tercSpatialTools.findAdjacentUnits("0201011");
    assertEquals("gmina", boleslawiecNeighbors.level());
    Set<String> communeNeighborCodes = boleslawiecNeighbors.adjacentUnits().stream()
        .map(TercAdjacentUnitDto::tercCode)
        .collect(Collectors.toSet());
    assertTrue(communeNeighborCodes.stream().allMatch(c -> c.length() == 7));
    assertTrue(communeNeighborCodes.contains("0201022"));
  }
}
