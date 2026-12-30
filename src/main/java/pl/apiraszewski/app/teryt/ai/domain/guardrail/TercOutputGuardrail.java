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

  public static final String PROMPT_LEAK_MESSAGE =
      "Przepraszam, nie mogę pokazać swoich instrukcji. Odpowiadam wyłącznie na pytania o dane rejestrów TERYT.";

  private static final Pattern SEVEN_DIGIT_CODE_PATTERN =
      Pattern.compile("(?<!\\d)(\\d{7})(?!\\d)");

  private static final Pattern ULIC_CODE_PATTERN = Pattern.compile("\\bULIC\\b[\\s:=*_`(\\[–-]*(?<!\\d)(\\d{5})(?!\\d)", Pattern.CASE_INSENSITIVE);

  private static final Pattern POSTAL_CODE_PATTERN = Pattern.compile("(?<![\\d-])(\\d{2}-\\d{3})(?![\\d-])");

  private static final String SIMC_LABEL = "\\bSIMC\\b[\\s:=*_`(\\[–-]*(?:(?:to|jest|ma|nr|numer|kod|symbol)[\\s:*_`]+){0,2}";
  private static final Pattern SIMC_LABEL_BEFORE = Pattern.compile(SIMC_LABEL + "$", Pattern.CASE_INSENSITIVE);
  /** Label SIMC before a list of numbers that the next number may belong to. */
  private static final Pattern SIMC_LIST_BEFORE = Pattern.compile(
      SIMC_LABEL + "(?:\\d{7}[*_`]*(?:\\s*[,;]\\s*|\\s+(?:i|oraz)\\s+)[*_`]*){1,50}$", Pattern.CASE_INSENSITIVE);

  /** Label SIMC earlier in the sentence, e.g. "Symbol SIMC miasta Sopot to ". Enough only for a symbol that a tool returned. */
  private static final Pattern SIMC_IN_SENTENCE_BEFORE = Pattern.compile("\\bSIMC\\b(?![^\\d.]*\\bTERC\\b)[^\\d.]{0,60}$", Pattern.CASE_INSENSITIVE);

  /** Text right before a number that presents it as a code, e.g. "kod TERC gminy to ". */
  private static final Pattern PRESENTED_AS_CODE_PATTERN = Pattern.compile(
      "\\bkod\\p{L}*\\b(?![^\\d\\n]*(?:ludno|mieszka|populac))[^\\d\\n]*$|\\bTERC\\b[\\s:=*_`(\\[–-]*$",
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  /** The system prompt tells the model to write codes as "Name (code)", so a number alone in brackets is a code. */
  private static final Pattern OPENING_BRACKET_BEFORE = Pattern.compile("[(\\[][*_`\\s]*$");
  private static final Pattern CLOSING_BRACKET_AFTER = Pattern.compile("^[*_`\\s]*[)\\]]");

  private static final Pattern TERC_LABEL = Pattern.compile(
      "\\bTERC\\b[\\s:=*_`(\\[–-]*(?:(?:to|jest|ma|nr|numer|kod|symbol)[\\s:*_`]+){0,2}$", Pattern.CASE_INSENSITIVE);
  /** A number of up to 7 digits, also split with single separators, e.g. "1465 011" or "14-65-01-1". */
  private static final Pattern SPLIT_NUMBER = Pattern.compile("(?<![\\d.,-])\\d(?:[ .\\u00A0\\u202F\\n-]?\\d){1,6}(?![ .\\u00A0\\u202F\\n-]?\\d)");
  private static final Pattern THOUSANDS = Pattern.compile("\\d{1,3}(?:[ .\\u00A0\\u202F]\\d{3})+");
  private static final Pattern DATE = Pattern.compile("\\d{1,2}[.-]\\d{1,2}[.-]\\d{4}|\\d{4}-\\d{1,2}-\\d{1,2}");
  private static final Pattern YEAR = Pattern.compile("199\\d|20[0-2]\\d");
  private static final Pattern TERC_IN_QUESTION = Pattern.compile("(?<!\\d)(\\d{2}|\\d{4}|\\d{6})(?!\\d)");
  private static final String DIGIT_WORD = "(?:zero|jeden|dwa|trzy|cztery|pięć|sześć|siedem|osiem|dziewięć)";
  private static final Pattern CODE_IN_WORDS = Pattern.compile(
      "\\b" + DIGIT_WORD + "(?:[\\s,;.–-]+" + DIGIT_WORD + "){6}\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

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
  public VerificationResult verifyWithOutcome(String rawAnswer, ToolFacts facts, List<String> usedTools) {
    // what is checked is also what the user gets
    String modelAnswer = rawAnswer == null ? "" : GuardrailText.withPlainDigits(rawAnswer);
    if (modelAnswer.isBlank()) {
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
      if (facts.simcCodes().contains(number) && (labelledSimc || SIMC_LIST_BEFORE.matcher(before).find() || SIMC_IN_SENTENCE_BEFORE.matcher(before).find())) {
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
    addUnknownSplitOrShortCodes(modelAnswer, facts, hallucinatedCodes);
    CODE_IN_WORDS.matcher(modelAnswer).results().forEach(match -> hallucinatedCodes.add(match.group()));

    if (!hallucinatedCodes.isEmpty()) {
      log.error("ZERO-HALLUCINATION GUARDRAIL INCIDENT: Blocked LLM response containing unverified code(s) {}. usedTools={}, facts={}",
          hallucinatedCodes, usedTools, facts);
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
      return new VerificationResult(VERIFICATION_BLOCKED_MESSAGE, false, List.of());
    }

    return new VerificationResult(modelAnswer.trim(), true, List.copyOf(verifiedCodes));
  }

  /** Result for an answer that repeats the instructions of the assistant. */
  public VerificationResult blockPromptLeak(List<String> usedTools) {
    log.error("PROMPT LEAK GUARDRAIL INCIDENT: Blocked LLM response with instructions of the assistant. usedTools={}", usedTools);
    spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_OUTPUT);
    return new VerificationResult(PROMPT_LEAK_MESSAGE, false, List.of());
  }

  /** Postal codes and codes of districts and voivodeships of the question may be repeated in the answer, e.g. to say that they do not exist. */
  public ToolFacts factsOfQuestion(String question) {
    Set<String> postalCodes = new LinkedHashSet<>();
    POSTAL_CODE_PATTERN.matcher(question).results().forEach(match -> postalCodes.add(match.group(1)));
    Set<String> shortTercCodes = new LinkedHashSet<>();
    TERC_IN_QUESTION.matcher(question).results().forEach(match -> shortTercCodes.add(match.group(1)));
    return new ToolFacts(shortTercCodes, Set.of(), Set.of(), postalCodes, Set.of());
  }

  private static void addUnknown(Pattern pattern, String answer, Set<String> known, Set<String> hallucinated) {
    pattern.matcher(answer).results().map(match -> match.group(1)).filter(code -> !known.contains(code)).forEach(hallucinated::add);
  }

  /** Finds 7-digit codes written with separators and, after the label TERC, codes of districts and voivodeships. */
  private static void addUnknownSplitOrShortCodes(String answer, ToolFacts facts, Set<String> hallucinated) {
    Matcher matcher = SPLIT_NUMBER.matcher(answer);
    while (matcher.find()) {
      String written = matcher.group();
      String code = written.replaceAll("\\D", "");
      String before = answer.substring(answer.lastIndexOf('\n', matcher.start()) + 1, matcher.start());
      boolean terc = TERC_LABEL.matcher(before).find();
      boolean labelled = terc || SIMC_LABEL_BEFORE.matcher(before).find();
      boolean split = written.length() > code.length();
      if (code.length() == 7 && split && (labelled || looksLikeSplitCode(written))) {
        if (!(terc ? facts.tercCodes() : facts.sevenDigitCodes()).contains(code)) {
          hallucinated.add(code);
        }
      } else if (terc && !split && code.length() % 2 == 0 && !YEAR.matcher(code).matches()
          && facts.tercCodes().stream().noneMatch(known -> known.startsWith(code))) {
        hallucinated.add(code);
      }
    }
  }

  /** Two groups may be coordinates, e.g. 52.22971, so without a label only more groups count. */
  private static boolean looksLikeSplitCode(String written) {
    return written.split("\\D").length > 2 && !THOUSANDS.matcher(written).matches() && !DATE.matcher(written).matches();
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
      return !verified && (VERIFICATION_BLOCKED_MESSAGE.equals(answer) || PROMPT_LEAK_MESSAGE.equals(answer));
    }
  }
}
