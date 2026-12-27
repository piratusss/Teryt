package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TercOutputGuardrailTest {

  private final TercOutputGuardrail guardrail = new TercOutputGuardrail();

  @Test
  void extractTercCodesFromToolOutputShouldOnlyReadOfficialTercFields() {
    String toolJson = """
        {
          "sourceTercCode": "1465011",
          "sourceName": "Warszawa",
          "radiusKm": 20.0,
          "postalSample": "1234567",
          "units": [
            {"tercCode": "1418043", "name": "Piaseczno", "population": 9876543},
            {"tercCode": "1421021", "name": "Pruszków"}
          ]
        }
        """;

    Set<String> codes = ToolFacts.of(toolJson).tercCodes();

    assertEquals(Set.of("1465011", "1418043", "1421021"), codes);
  }

  @Test
  void extractSevenDigitCodesShouldFindStandaloneCodesAndIgnoreLongerNumbers() {
    String answer = "Warszawa (1465011) graniczy z gminą **1418043**, nie mylić z 12345678 ani 1465.";

    Set<String> codes = guardrail.extractSevenDigitCodes(answer);

    assertEquals(Set.of("1465011", "1418043"), codes);
  }

  @Test
  void verifyShouldAllowAnswerWhenAllSevenDigitCodesCameFromToolOutputs() {
    String answer = "Gmina miejska Bolesławiec ma kod TERC 0201011 i graniczy z gminą wiejską Bolesławiec (0201022).";

    String verified = verify(
        answer,
        Set.of("0201011", "0201022"),
        List.of("searchTercSemantic", "findAdjacentUnits")
    );

    assertEquals(answer, verified);
  }

  @Test
  void verifyShouldBlockAnswerWhenModelHallucinatesSevenDigitTercCode() {
    String hallucinated = "Warszawa (1465011) graniczy również z fikcyjną gminą o kodzie 1465999.";

    String verified = verify(
        hallucinated,
        Set.of("1465011", "1418043"),
        List.of("getUnitDetails", "findAdjacentUnits")
    );

    assertEquals(TercOutputGuardrail.VERIFICATION_BLOCKED_MESSAGE, verified);
  }

  @Test
  void verifyShouldBlockAnswerWhenModelCitesSevenDigitCodeWithoutCallingAnyTool() {
    String guessedFromMemory = "Kod TERC dla Krakowa to 1261011.";

    String verified = verify(guessedFromMemory, Set.of(), List.of());

    assertEquals(TercOutputGuardrail.VERIFICATION_BLOCKED_MESSAGE, verified);
  }

  @Test
  void verifyShouldAllowPoliteOffTopicRefusalWithNoSevenDigitCodes() {
    String refusal = "Przepraszam, pomagam wyłącznie w pytaniach dotyczących polskiego rejestru TERC i analiz przestrzennych.";

    String verified = verify(refusal, Set.of(), List.of());

    assertEquals(refusal, verified);
  }

  @Test
  void verifyShouldHandleEmptyOrBlankModelOutputGracefully() {
    String verified = verify("   ", Set.of("1465011"), List.of("getUnitDetails"));
    assertEquals(TercOutputGuardrail.EMPTY_MODEL_RESPONSE_MESSAGE, verified);
    assertTrue(verified.contains("TERC"));
  }

  @Test
  void verifyWithOutcomeShouldDistinguishVerifiedAndBlockedResponses() {
    TercOutputGuardrail.VerificationResult ok = guardrail.verifyWithOutcome(
        "Warszawa ma kod 1465011 i graniczy z Piasecznem (1418043).",
        facts(Set.of("1465011", "1418043", "1261011"), Set.of()),
        List.of("getUnitDetails", "findAdjacentUnits")
    );
    assertTrue(ok.verified());
    assertEquals("Warszawa ma kod 1465011 i graniczy z Piasecznem (1418043).", ok.answer());
    assertEquals(List.of("1465011", "1418043"), ok.verifiedTercCodes());

    TercOutputGuardrail.VerificationResult noCodes = guardrail.verifyWithOutcome(
        "Przepraszam, pomagam wyłącznie w pytaniach o rejestr TERC.", facts(Set.of(), Set.of()), List.of()
    );
    assertTrue(noCodes.verified());
    assertTrue(noCodes.verifiedTercCodes().isEmpty());

    TercOutputGuardrail.VerificationResult blocked = guardrail.verifyWithOutcome(
        "Zmyślony kod 1499999.", facts(Set.of("1465011"), Set.of()), List.of("getUnitDetails")
    );
    assertFalse(blocked.verified());
    assertEquals(TercOutputGuardrail.VERIFICATION_BLOCKED_MESSAGE, blocked.answer());
    assertTrue(blocked.verifiedTercCodes().isEmpty());

    TercOutputGuardrail.VerificationResult empty = guardrail.verifyWithOutcome(
        "   ", facts(Set.of("1465011"), Set.of()), List.of("getUnitDetails")
    );
    assertFalse(empty.verified());
    assertEquals(TercOutputGuardrail.EMPTY_MODEL_RESPONSE_MESSAGE, empty.answer());
    assertTrue(empty.verifiedTercCodes().isEmpty());
  }

  @Test
  void extractPopulationsFromToolOutputShouldOnlyReadPopulationFields() {
    assertEquals(Set.of("1866729", "36642"), countsOf(
        "[{\"tercCode\":\"1465011\",\"areaKm2\":517.2,\"population\":1866729},"
            + "{\"name\":\"5555555\",\"population\" : 36642},{\"population\":null}]"));
    assertTrue(countsOf(null).isEmpty());
  }

  @Test
  void verifyWithOutcomeShouldAllowPopulationReturnedByToolButNotReportItAsTercCode() {
    String answer = "Warszawa (kod TERC: 1465011) ma 1866729 mieszkańców.";

    TercOutputGuardrail.VerificationResult result = guardrail.verifyWithOutcome(
        answer, facts(Set.of("1465011"), Set.of("1866729")), List.of("getUnitDetails"));

    assertTrue(result.verified());
    assertEquals(answer, result.answer());
    assertEquals(List.of("1465011"), result.verifiedTercCodes());
  }

  @Test
  void verifyWithOutcomeShouldBlockMadeUpPopulation() {
    assertTrue(guardrail.verifyWithOutcome("Warszawa ma 1900000 mieszkańców.",
        facts(Set.of("1465011"), Set.of("1866729")), List.of("getUnitDetails")).isBlocked());
  }

  @Test
  void verifyWithOutcomeShouldAllowDescribedPopulationInBrackets() {
    for (String answer : List.of("Warszawa (1866729 mieszkańców)", "Warszawa (ludność: 1866729)")) {
      assertTrue(guardrail.verifyWithOutcome(answer,
          facts(Set.of("1465011"), Set.of("1866729")), List.of("getUnitDetails")).verified(), answer);
    }
  }

  @Test
  void verifyWithOutcomeShouldBlockPopulationPresentedAsTercCode() {
    for (String answer : List.of("Kod TERC: 1866729.", "Kod TERC to **1866729**", "kod TERC gminy to 1866729",
        "Ludność: 1866729, a kod TERC 1866729", "Warszawa (1866729)", "Warszawa (**1866729**)",
        "Warszawa (TERC 1866729)", "Warszawa, TERC: **1866729**")) {
      assertTrue(guardrail.verifyWithOutcome(answer,
          facts(Set.of("1465011"), Set.of("1866729")), List.of("getUnitDetails")).isBlocked(), answer);
    }
  }

  @Test
  void shouldIncrementOutputGuardrailBlockMetricOnlyOnUnverifiedSevenDigitCodes() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    TercOutputGuardrail meteredGuardrail = new TercOutputGuardrail(new SpatialAiMetrics(registry));

    meteredGuardrail.verifyWithOutcome("Warszawa (1465011)", facts(Set.of("1465011"), Set.of()), List.of("getUnitDetails"));
    meteredGuardrail.verifyWithOutcome("   ", facts(Set.of("1465011"), Set.of()), List.of("getUnitDetails"));
    assertNull(registry.find(SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS).counter());

    TercOutputGuardrail.VerificationResult blocked = meteredGuardrail.verifyWithOutcome(
        "Zmyślony kod 1499999.", facts(Set.of("1465011"), Set.of()), List.of("getUnitDetails")
    );
    assertTrue(blocked.isBlocked());

    Counter counter = registry.find(SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS)
        .tag(SpatialAiMetrics.TAG_LAYER, SpatialAiMetrics.LAYER_OUTPUT)
        .counter();
    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void simcSymbolShouldPassOnlyWithItsLabelAndOnlyWhenAToolReturnedIt() {
    ToolFacts facts = ToolFacts.of("{\"simcCode\":\"0191230\",\"tercCode\":\"0206011\",\"commune\":\"Karpacz\"},{\"simcCode\":\"0191246\"}");

    TercOutputGuardrail.VerificationResult ok = guardrail.verifyWithOutcome(
        "Karpacz (SIMC 0191230), gmina Karpacz (0206011).", facts, List.of());
    assertTrue(ok.verified());
    assertEquals(List.of("0206011"), ok.verifiedTercCodes());
    for (String answer : List.of("Symbol SIMC: **0191230**", "symbole SIMC to 0191230 oraz 0191246", "Karpacz (SIMC 0191230, 0206011)")) {
      assertTrue(guardrail.verifyWithOutcome(answer, facts, List.of()).verified(), answer);
    }
    for (String answer : List.of("Karpacz (0191230)", "kod TERC 0191230", "Karpacz (SIMC 0191231)", "SIMC 0206011")) {
      assertFalse(guardrail.verifyWithOutcome(answer, facts, List.of()).verified(), answer);
    }
  }

  @Test
  void ulicAndPostalCodesShouldComeFromToolsOrFromTheQuestion() {
    ToolFacts facts = ToolFacts.of("{\"ulicCode\":\"12400\",\"postalCode\":\"58-540\"}").plus(guardrail.factsOfQuestion("Co ma kod 99-999?"));

    for (String answer : List.of("ul. Konstytucji (ULIC 12400), kod 58-540", "Kodu 99-999 nie ma w rejestrze", "tel. 75-761-1234", "12345 ulic")) {
      assertTrue(guardrail.verifyWithOutcome(answer, facts, List.of()).verified(), answer);
    }
    for (String answer : List.of("ULIC: 12401", "kod pocztowy 58-541")) {
      assertFalse(guardrail.verifyWithOutcome(answer, facts, List.of()).verified(), answer);
    }
  }

  private String verify(String answer, Set<String> tercCodes, List<String> usedTools) {
    return guardrail.verifyWithOutcome(answer, facts(tercCodes, Set.of()), usedTools).answer();
  }

  private static ToolFacts facts(Set<String> tercCodes, Set<String> counts) {
    return new ToolFacts(tercCodes, Set.of(), Set.of(), Set.of(), counts);
  }

  private static Set<String> countsOf(String toolOutput) {
    return ToolFacts.of(toolOutput).counts();
  }
}
