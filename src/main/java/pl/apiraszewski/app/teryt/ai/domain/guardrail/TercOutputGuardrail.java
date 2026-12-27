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
 * Zero-Hallucination output guardrail ensuring that every TERC, SIMC, ULIC and postal code
 * present in the LLM response originated from deterministic tool outputs within the same request.
 */
@Component
@Slf4j
public class TercOutputGuardrail {

  public static final String VERIFICATION_BLOCKED_MESSAGE =
      "Przepraszam, odpowiedź została zablokowana przez system weryfikacji danych TERC — "
          + "wykryto niezweryfikowany kod, który nie pochodzi z oficjalnych narzędzi rejestru. "
          + "Spróbuj doprecyzować zapytanie.";

  public static final String EMPTY_MODEL_RESPONSE_MESSAGE =
      "Przepraszam, nie udało się wygenerować odpowiedzi na podstawie danych rejestru TERC. Spróbuj ponownie.";

  private static final Pattern SEVEN_DIGIT_CODE_PATTERN =
      Pattern.compile("(?<!\\d)(\\d{7})(?!\\d)");

  private static final Pattern ULIC_CODE_PATTERN = Pattern.compile("\\bULIC\\b[\\s:=*_`(\\[–-]*(?<!\\d)(\\d{5})(?!\\d)", Pattern.CASE_INSENSITIVE);

  private static final Pattern POSTAL_CODE_PATTERN = Pattern.compile("(?<![\\d-])(\\d{2}-\\d{3})(?![\\d-])");

  private static final String SIMC_LABEL = "\\bSIMC\\b[\\s:=*_`(\\[–-]*(?:(?:to|jest|ma|nr|numer|kod|symbol)[\\s:*_`]+){0,2}";
  private static final Pattern SIMC_LABEL_BEFORE = Pattern.compile(SIMC_LABEL + "$", Pattern.CASE_INSENSITIVE);
  /** Label SIMC before a list of numbers that the next number may belong to. */
  private static final Pattern SIMC_LIST_BEFORE = Pattern.compile(
      SIMC_LABEL + "(?:\\d{7}[*_`]*(?:\\s*[,;]\\s*|\\s+(?:i|oraz)\\s+)[*_`]*){1,50}$", Pattern.CASE_INSENSITIVE);

  /** Text right before a number that presents it as a code, e.g. "kod TERC gminy to ". */
  private static final Pattern PRESENTED_AS_CODE_PATTERN = Pattern.compile(
      "\\bkod\\p{L}*\\b(?![^\\d\\n]*(?:ludno|mieszka|populac))[^\\d\\n]*$|\\bTERC\\b[\\s:=*_`(\\[–-]*$",
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  /** The system prompt tells the model to write codes as "Name (code)", so a number alone in brackets is a code. */
  private static final Pattern OPENING_BRACKET_BEFORE = Pattern.compile("[(\\[][*_`\\s]*$");
  private static final Pattern CLOSING_BRACKET_AFTER = Pattern.compile("^[*_`\\s]*[)\\]]");

  private final SpatialAiMetrics spatialAiMetrics;

  public TercOutputGuardrail() {
    this(SpatialAiMetrics.noop());
  }

  @Autowired
  public TercOutputGuardrail(SpatialAiMetrics spatialAiMetrics) {
    this.spatialAiMetrics = Objects.requireNonNull(spatialAiMetrics, "spatialAiMetrics must not be null");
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
   * Verifies the LLM response and returns the safe text, whether verification succeeded
   * (used by FinOps caching to guarantee blocked or empty responses are never cached),
   * and the ordered list of verified 7-digit TERC codes referenced in the answer.
   *
   * <p>A 7-digit number must be a TERC code from a tool. It may also be a SIMC symbol from a tool, but only when the answer
   * labels it so, or a number of inhabitants or records, unless the answer presents it as a code. Neither is reported
   * as a verified TERC code.
   */
  public VerificationResult verifyWithOutcome(String modelAnswer, ToolFacts facts, List<String> usedTools) {
    if (modelAnswer == null || modelAnswer.isBlank()) {
      log.warn("OUTPUT GUARDRAIL: LLM returned an empty response. usedTools={}", usedTools);
      return new VerificationResult(EMPTY_MODEL_RESPONSE_MESSAGE, false, List.of());
    }

    Set<String> verifiedCodes = new LinkedHashSet<>();
    Set<String> hallucinatedCodes = new LinkedHashSet<>();
    Matcher matcher = SEVEN_DIGIT_CODE_PATTERN.matcher(modelAnswer);
    while (matcher.find()) {
      String number = matcher.group(1);
      String before = modelAnswer.substring(modelAnswer.lastIndexOf('\n', matcher.start()) + 1, matcher.start());
      boolean labelledSimc = SIMC_LABEL_BEFORE.matcher(before).find();
      if (facts.simcCodes().contains(number) && (labelledSimc || SIMC_LIST_BEFORE.matcher(before).find())) {
        continue;
      }
      if (labelledSimc) {
        hallucinatedCodes.add(number);
      } else if (facts.tercCodes().contains(number)) {
        verifiedCodes.add(number);
      } else if (!facts.counts().contains(number) || isPresentedAsCode(before, modelAnswer.substring(matcher.end()))) {
        hallucinatedCodes.add(number);
      }
    }
    addUnknown(ULIC_CODE_PATTERN, modelAnswer, facts.ulicCodes(), hallucinatedCodes);
    addUnknown(POSTAL_CODE_PATTERN, modelAnswer, facts.postalCodes(), hallucinatedCodes);

    if (!hallucinatedCodes.isEmpty()) {
      log.error("ZERO-HALLUCINATION GUARDRAIL INCIDENT: Blocked LLM response containing unverified code(s) {}. usedTools={}, facts={}",
          hallucinatedCodes, usedTools, facts);
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
      return new VerificationResult(VERIFICATION_BLOCKED_MESSAGE, false, List.of());
    }

    return new VerificationResult(modelAnswer.trim(), true, List.copyOf(verifiedCodes));
  }

  /** Postal codes of the question may be repeated in the answer, e.g. to say that they do not exist. */
  public ToolFacts factsOfQuestion(String question) {
    Set<String> postalCodes = new LinkedHashSet<>();
    POSTAL_CODE_PATTERN.matcher(question).results().forEach(match -> postalCodes.add(match.group(1)));
    return new ToolFacts(Set.of(), Set.of(), Set.of(), postalCodes, Set.of());
  }

  private static void addUnknown(Pattern pattern, String answer, Set<String> known, Set<String> hallucinated) {
    pattern.matcher(answer).results().map(match -> match.group(1)).filter(code -> !known.contains(code)).forEach(hallucinated::add);
  }

  private static boolean isPresentedAsCode(String before, String after) {
    return PRESENTED_AS_CODE_PATTERN.matcher(before).find()
        || (OPENING_BRACKET_BEFORE.matcher(before).find() && CLOSING_BRACKET_AFTER.matcher(after).find());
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
