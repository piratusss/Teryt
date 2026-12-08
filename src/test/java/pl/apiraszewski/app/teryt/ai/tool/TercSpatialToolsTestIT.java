package pl.apiraszewski.app.teryt.ai.tool;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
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
