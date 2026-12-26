package pl.apiraszewski.app.teryt.ai.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import pl.apiraszewski.app.teryt.ai.tool.model.TercAdjacentUnitsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercSemanticCandidate;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitDetailsDto;
import pl.apiraszewski.app.teryt.ai.tool.model.TercUnitsInRadiusDto;
import pl.apiraszewski.app.teryt.border.domain.model.TercAdjacentUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercNearbyUnitInfo;
import pl.apiraszewski.app.teryt.border.domain.model.TercSpatialLevel;
import pl.apiraszewski.app.teryt.border.domain.model.TercUnitSpatialInfo;
import pl.apiraszewski.app.teryt.border.domain.model.repository.TercSpatialRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercHybridMatch;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercEmbeddingRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.time.Year;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TercSpatialToolsTest {

  @Mock
  private EmbeddingModel embeddingModel;

  @Mock
  private TercEmbeddingRepository tercEmbeddingRepository;

  @Mock
  private TercSpatialRepository tercSpatialRepository;

  @Mock
  private TercRepository tercRepository;

  @Mock
  private TercYearRepository tercYearRepository;

  private TercSpatialTools tools;

  @BeforeEach
  void setUp() {
    tools = new TercSpatialTools(
        embeddingModel,
        tercEmbeddingRepository,
        tercSpatialRepository,
        tercRepository,
        tercYearRepository
    );
  }

  @Test
  void shouldExposeFourSpringAiToolsWithPolishDescriptions() {
    ToolCallback[] callbacks = ToolCallbacks.from(tools);

    assertEquals(4, callbacks.length);
    Set<String> names = Arrays.stream(callbacks)
        .map(cb -> cb.getToolDefinition().name())
        .collect(Collectors.toSet());
    assertEquals(
        Set.of("searchTercSemantic", "getUnitDetails", "findUnitsInRadius", "findAdjacentUnits"),
        names
    );

    for (ToolCallback callback : callbacks) {
      String description = callback.getToolDefinition().description();
      assertNotNull(description);
      assertFalse(description.isBlank(), "Tool description must not be blank for " + callback.getToolDefinition().name());
      assertNotNull(callback.getToolDefinition().inputSchema());
    }
  }

  @Test
  void searchTercSemanticShouldReturnTop5CandidatesWithRoundedScore() {
    float[] vector = new float[]{1.0f, 0.0f};
    when(embeddingModel.embed("Warszawa mazowieckie")).thenReturn(vector);

    List<TercHybridMatch> repoMatches = new ArrayList<>();
    for (int i = 0; i < 7; i++) {
      repoMatches.add(new TercHybridMatch(
          "14650" + i + "1",
          UUID.randomUUID(),
          "Jednostka " + i,
          "gmina miejska",
          "mazowieckie",
          "content " + i,
          0.03278689 - i * 0.001,
          0.98 - i * 0.05,
          i + 1,
          1.0 - i * 0.1,
          i + 1
      ));
    }
    when(tercEmbeddingRepository.findTopKHybrid("Warszawa mazowieckie", vector, TercSpatialTools.SEMANTIC_TOP_K))
        .thenReturn(repoMatches);

    List<TercSemanticCandidate> result = tools.searchTercSemantic("  Warszawa mazowieckie  ");

    assertEquals(5, result.size());
    assertEquals("1465001", result.get(0).tercCode());
    assertEquals("Jednostka 0", result.get(0).name());
    assertEquals("gmina miejska", result.get(0).type());
    assertEquals("mazowieckie", result.get(0).voivodeship());
    assertEquals(0.032787, result.get(0).score());
    verify(tercEmbeddingRepository).findTopKHybrid("Warszawa mazowieckie", vector, 5);
  }

  @Test
  void searchTercSemanticShouldRejectBlankOrOversizedQuery() {
    assertThrows(IllegalArgumentException.class, () -> tools.searchTercSemantic(null));
    assertThrows(IllegalArgumentException.class, () -> tools.searchTercSemantic("   "));
    assertThrows(IllegalArgumentException.class, () -> tools.searchTercSemantic("a".repeat(501)));
    verifyNoInteractions(embeddingModel, tercEmbeddingRepository);
  }

  @Test
  void getUnitDetailsShouldReturnLightweightDtoWithCentroid() {
    stubLatestYear(2024);
    TercUnitSpatialInfo info = new TercUnitSpatialInfo(
        "1465011",
        "Warszawa",
        "gmina miejska, miasto stołeczne",
        TercSpatialLevel.COMMUNE,
        "mazowieckie",
        "Warszawa",
        52.237049,
        21.017532,
        517.24, 1_866_729
    );
    when(tercSpatialRepository.findUnitDetails("1465011", 2024)).thenReturn(Optional.of(info));

    TercUnitDetailsDto details = tools.getUnitDetails("1465011");

    assertEquals("1465011", details.tercCode());
    assertEquals("Warszawa", details.name());
    assertEquals("gmina miejska, miasto stołeczne", details.type());
    assertEquals("gmina", details.level());
    assertEquals("mazowieckie", details.voivodeship());
    assertEquals("Warszawa", details.district());
    assertEquals(52.237049, details.centroidLat());
    assertEquals(21.017532, details.centroidLon());
    assertEquals(517.24, details.areaKm2());
    assertEquals(1_866_729, details.population());
  }

  @Test
  void getUnitDetailsShouldRejectInvalidOrUnknownTercCode() {
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails(null));
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails("   "));
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails("ABC"));
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails("1"));
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails("12345678"));
    verifyNoInteractions(tercSpatialRepository);

    stubLatestYear(2024);
    when(tercSpatialRepository.findUnitDetails("99     ", 2024)).thenReturn(Optional.empty());
    assertThrows(IllegalArgumentException.class, () -> tools.getUnitDetails("99"));
  }

  @Test
  void findUnitsInRadiusShouldRejectRadiusExceedingMaxSafetyLimit100Km() {
    IllegalArgumentException ex1 = assertThrows(
        IllegalArgumentException.class,
        () -> tools.findUnitsInRadius("1465011", 100.01)
    );
    assertTrue(ex1.getMessage().contains("100.0"));

    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", 150.0));
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", 500.0));
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", Double.POSITIVE_INFINITY));

    verifyNoInteractions(tercSpatialRepository, tercYearRepository);
  }

  @Test
  void findUnitsInRadiusShouldRejectNonPositiveOrNanRadius() {
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", 0.0));
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", -10.0));
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", Double.NaN));
    assertThrows(IllegalArgumentException.class, () -> tools.findUnitsInRadius("1465011", Double.NEGATIVE_INFINITY));

    verifyNoInteractions(tercSpatialRepository, tercYearRepository);
  }

  @Test
  void findUnitsInRadiusShouldAllowBoundary100KmAndEnforceLimit50() {
    stubLatestYear(2024);
    TercUnitSpatialInfo source = new TercUnitSpatialInfo(
        "1465011", "Warszawa", "gmina miejska, miasto stołeczne", TercSpatialLevel.COMMUNE,
        "mazowieckie", "Warszawa", 52.23, 21.01, 517.24, null
    );
    when(tercSpatialRepository.findUnitDetails("1465011", 2024)).thenReturn(Optional.of(source));

    List<TercNearbyUnitInfo> oversized = new ArrayList<>();
    for (int i = 0; i < 65; i++) {
      oversized.add(new TercNearbyUnitInfo(
          String.format("1418%02d2", (i % 90) + 1),
          "Gmina " + i,
          "gmina wiejska",
          "mazowieckie",
          "piaseczyński",
          i * 1.5
      ));
    }
    when(tercSpatialRepository.findUnitsInRadius("1465011", TercSpatialLevel.COMMUNE, 2024, 100_000.0, 50))
        .thenReturn(oversized);

    TercUnitsInRadiusDto result = tools.findUnitsInRadius("1465011", 100.0);

    assertEquals("1465011", result.sourceTercCode());
    assertEquals("Warszawa", result.sourceName());
    assertEquals("gmina", result.level());
    assertEquals(100.0, result.radiusKm());
    assertEquals(50, result.maxLimit());
    assertEquals(50, result.count());
    assertEquals(50, result.units().size());
    assertTrue(result.note().contains("TYLKO 20 pierwszych"), result.note());
    assertTrue(result.note().contains("co najmniej 50"), result.note());
    verify(tercSpatialRepository).findUnitsInRadius("1465011", TercSpatialLevel.COMMUNE, 2024, 100_000.0, 50);
  }

  @Test
  void findUnitsInRadiusShouldLimitTheAnswerOnlyForLongLists() {
    stubLatestYear(2024);
    when(tercSpatialRepository.findUnitDetails("0206011", 2024)).thenReturn(Optional.of(new TercUnitSpatialInfo(
        "0206011", "Karpacz", "gmina miejska", TercSpatialLevel.COMMUNE, "dolnośląskie", "karkonoski", 50.77, 15.75, 37.99, null)));
    TercNearbyUnitInfo unit = new TercNearbyUnitInfo("0206021", "Kowary", "gmina miejska", "dolnośląskie", "karkonoski", 0.0);
    when(tercSpatialRepository.findUnitsInRadius("0206011", TercSpatialLevel.COMMUNE, 2024, 10_000.0, 50))
        .thenReturn(java.util.Collections.nCopies(20, unit), java.util.Collections.nCopies(21, unit));

    assertNull(tools.findUnitsInRadius("0206011", 10.0).note());
    assertTrue(tools.findUnitsInRadius("0206011", 10.0).note().contains("wszystkich jest 21."));
  }

  @Test
  void findUnitsInRadiusShouldRejectUnitWithoutPostGisGeometry() {
    stubLatestYear(2024);
    TercUnitSpatialInfo dzielnica = new TercUnitSpatialInfo(
        "1465058", "Mokotów", "dzielnica", TercSpatialLevel.COMMUNE,
        "mazowieckie", "Warszawa", null, null, null, null
    );
    when(tercSpatialRepository.findUnitDetails("1465058", 2024)).thenReturn(Optional.of(dzielnica));

    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> tools.findUnitsInRadius("1465058", 10.0)
    );
    assertTrue(ex.getMessage().contains("nie posiada geometrii"));
    verify(tercSpatialRepository, org.mockito.Mockito.never())
        .findUnitsInRadius(anyString(), any(), anyInt(), anyDouble(), anyInt());
  }

  @Test
  void findAdjacentUnitsShouldReturnSameLevelNeighborsAndEnforceLimit50() {
    stubLatestYear(2024);
    TercUnitSpatialInfo mazowieckie = new TercUnitSpatialInfo(
        "14", "MAZOWIECKIE", "województwo", TercSpatialLevel.VOIVODESHIP,
        "mazowieckie", null, 52.35, 21.05, 35558.0, null
    );
    when(tercSpatialRepository.findUnitDetails("14     ", 2024)).thenReturn(Optional.of(mazowieckie));

    List<TercAdjacentUnitInfo> neighbors = List.of(
        new TercAdjacentUnitInfo("04", "KUJAWSKO-POMORSKIE", "województwo", "kujawsko-pomorskie", null),
        new TercAdjacentUnitInfo("06", "LUBELSKIE", "województwo", "lubelskie", null)
    );
    when(tercSpatialRepository.findAdjacentUnits("14     ", TercSpatialLevel.VOIVODESHIP, 2024, 50))
        .thenReturn(neighbors);

    TercAdjacentUnitsDto result = tools.findAdjacentUnits("14");

    assertEquals("14", result.sourceTercCode());
    assertEquals("MAZOWIECKIE", result.sourceName());
    assertEquals("województwo", result.level());
    assertEquals(2, result.count());
    assertEquals(List.of("04", "06"), result.adjacentUnits().stream().map(u -> u.tercCode()).toList());
    verify(tercSpatialRepository).findAdjacentUnits("14     ", TercSpatialLevel.VOIVODESHIP, 2024, 50);
  }

  @Test
  void findAdjacentUnitsShouldRejectUnitWithoutPostGisGeometry() {
    stubLatestYear(2024);
    TercUnitSpatialInfo dzielnica = new TercUnitSpatialInfo(
        "1465058", "Mokotów", "dzielnica", TercSpatialLevel.COMMUNE,
        "mazowieckie", "Warszawa", null, null, null, null
    );
    when(tercSpatialRepository.findUnitDetails("1465058", 2024)).thenReturn(Optional.of(dzielnica));

    assertThrows(IllegalArgumentException.class, () -> tools.findAdjacentUnits("1465058"));
    verify(tercSpatialRepository, org.mockito.Mockito.never())
        .findAdjacentUnits(anyString(), any(), anyInt(), anyInt());
  }

  private void stubLatestYear(int year) {
    when(tercYearRepository.existsById(any(Year.class))).thenReturn(false);
    when(tercYearRepository.findAllYearsOrdered()).thenReturn(List.of(Year.of(year)));
  }
}
