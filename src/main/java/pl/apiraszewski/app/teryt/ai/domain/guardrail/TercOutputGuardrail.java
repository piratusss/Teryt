package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zero-Hallucination output guardrail ensuring that every 7-digit TERC code
 * present in the LLM response originated from deterministic tool outputs within the same request.
 */
@Component
@Slf4j
public class TercOutputGuardrail {

  public static final String VERIFICATION_BLOCKED_MESSAGE =
      "Przepraszam, odpowiedź została zablokowana przez system weryfikacji danych TERC — "
          + "wykryto niezweryfikowany kod TERC, który nie pochodzi z oficjalnych narzędzi rejestru. "
          + "Spróbuj doprecyzować zapytanie.";

  public static final String EMPTY_MODEL_RESPONSE_MESSAGE =
      "Przepraszam, nie udało się wygenerować odpowiedzi na podstawie danych rejestru TERC. Spróbuj ponownie.";

  private static final Pattern TOOL_JSON_TERC_CODE_PATTERN =
      Pattern.compile("\"(?:tercCode|sourceTercCode)\"\\s*:\\s*\"(\\d{2,7})\"");

  private static final Pattern SEVEN_DIGIT_CODE_PATTERN =
      Pattern.compile("(?<!\\d)(\\d{7})(?!\\d)");

  private final SpatialAiMetrics spatialAiMetrics;

  public TercOutputGuardrail() {
    this(SpatialAiMetrics.noop());
  }

  @Autowired
  public TercOutputGuardrail(SpatialAiMetrics spatialAiMetrics) {
    this.spatialAiMetrics = Objects.requireNonNull(spatialAiMetrics, "spatialAiMetrics must not be null");
  }

  /**
   * Extracts verified TERC codes strictly from JSON {@code tercCode} and {@code sourceTercCode}
   * fields emitted by {@code TercSpatialTools}.
   */
  public Set<String> extractTercCodesFromToolOutput(String toolOutput) {
    Set<String> codes = new LinkedHashSet<>();
    if (toolOutput == null || toolOutput.isBlank()) {
      return codes;
    }

    Matcher matcher = TOOL_JSON_TERC_CODE_PATTERN.matcher(toolOutput);
    while (matcher.find()) {
      codes.add(matcher.group(1));
    }
    return codes;
  }

  /**
   * Extracts all standalone 7-digit numeric codes from the LLM answer text.
   */
  public Set<String> extractSevenDigitCodes(String modelText) {
    Set<String> codes = new LinkedHashSet<>();
    if (modelText == null || modelText.isBlank()) {
      return codes;
    }

    Matcher matcher = SEVEN_DIGIT_CODE_PATTERN.matcher(modelText);
    while (matcher.find()) {
      codes.add(matcher.group(1));
    }
    return codes;
  }

  /**
   * Verifies that every 7-digit code cited by the model is present in {@code observedTercCodes}.
   * Blocks the response and logs a security incident if any hallucinated code is detected.
   */
  public String verify(String modelAnswer, Set<String> observedTercCodes, List<String> usedTools) {
    return verifyWithOutcome(modelAnswer, observedTercCodes, usedTools).answer();
  }

  /**
   * Verifies the LLM response and returns the safe text, whether verification succeeded
   * (used by FinOps caching to guarantee blocked or empty responses are never cached),
   * and the ordered list of verified 7-digit TERC codes referenced in the answer.
   */
  public VerificationResult verifyWithOutcome(
      String modelAnswer,
      Set<String> observedTercCodes,
      List<String> usedTools
  ) {
    if (modelAnswer == null || modelAnswer.isBlank()) {
      log.warn("OUTPUT GUARDRAIL: LLM returned an empty response. usedTools={}", usedTools);
      return new VerificationResult(EMPTY_MODEL_RESPONSE_MESSAGE, false, List.of());
    }

    Set<String> citedCodes = extractSevenDigitCodes(modelAnswer);
    if (citedCodes.isEmpty()) {
      return new VerificationResult(modelAnswer.trim(), true, List.of());
    }

    Set<String> allowed = observedTercCodes == null ? Set.of() : observedTercCodes;
    Set<String> hallucinatedCodes = new LinkedHashSet<>();
    for (String code : citedCodes) {
      if (!allowed.contains(code)) {
        hallucinatedCodes.add(code);
      }
    }

    if (!hallucinatedCodes.isEmpty()) {
      log.error(
          "ZERO-HALLUCINATION GUARDRAIL INCIDENT: Blocked LLM response containing unverified 7-digit TERC code(s) {}. usedTools={}, observedTercCodes={}",
          hallucinatedCodes,
          usedTools,
          allowed
      );
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
      return new VerificationResult(VERIFICATION_BLOCKED_MESSAGE, false, List.of());
    }

    return new VerificationResult(modelAnswer.trim(), true, List.copyOf(citedCodes));
  }

  /**
   * Result of output guardrail verification indicating whether the answer passed all checks
   * along with the verified 7-digit TERC codes referenced in the response.
   */
  public record VerificationResult(String answer, boolean verified, List<String> verifiedTercCodes) {

    public VerificationResult {
      verifiedTercCodes = verifiedTercCodes == null ? List.of() : List.copyOf(verifiedTercCodes);
    }

    public VerificationResult(String answer, boolean verified) {
      this(answer, verified, List.of());
    }

    public boolean isBlocked() {
      return !verified && VERIFICATION_BLOCKED_MESSAGE.equals(answer);
    }
  }
}
