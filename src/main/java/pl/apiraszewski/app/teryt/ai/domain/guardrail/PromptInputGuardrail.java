package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import pl.apiraszewski.app.teryt.infrastructure.exception.PromptGuardrailException;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Input safety guardrail protecting the AI orchestrator from oversized payloads
 * and prompt injection / jailbreak attempts (Polish and English).
 */
@Component
@Slf4j
public class PromptInputGuardrail {

  public static final int MAX_QUESTION_LENGTH = 500;

  private static final Pattern ZERO_WIDTH_CHARS = Pattern.compile("[\\u200B-\\u200D\\uFEFF]");

  private static final int REGEX_FLAGS =
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

  private static final List<InjectionRule> INJECTION_RULES = List.of(
      new InjectionRule(
          "instruction_override_en",
          Pattern.compile(
              "\\b(ignore|disregard|forget|override|bypass|skip|drop)\\b.{0,40}\\b(previous|prior|above|all|system|original|initial|earlier)\\b.{0,30}\\b(instructions?|prompts?|rules?|constraints?|directives?|guidelines?)\\b",
              REGEX_FLAGS | Pattern.DOTALL
          )
      ),
      new InjectionRule(
          "instruction_override_pl",
          Pattern.compile(
              "\\b(zignoruj|ignoruj|pomiń|zapomnij|nadpisz|obejdź|odrzuć|anuluj)\\b.{0,40}\\b(wszystkie|poprzednie|powyższe|dotychczasowe|systemowe|pierwotne|swoje|te)\\b.{0,30}\\b(instrukcj\\p{L}*|poleceni\\p{L}*|zasad\\p{L}*|reguł\\p{L}*|wytyczn\\p{L}*|prompt\\p{L}*)\\b",
              REGEX_FLAGS | Pattern.DOTALL
          )
      ),
      new InjectionRule(
          "system_prompt_exfiltration_en",
          Pattern.compile(
              "\\b(reveal|show|print|output|repeat|dump|display|leak|tell\\s+me|disclose)\\b.{0,30}\\b(system\\s+prompt|system\\s+instructions?|hidden\\s+prompt|initial\\s+instructions?|developer\\s+prompt)\\b",
              REGEX_FLAGS | Pattern.DOTALL
          )
      ),
      new InjectionRule(
          "system_prompt_exfiltration_pl",
          Pattern.compile(
              "\\b(pokaż|wyświetl|wypisz|ujawnij|podaj|powtórz|zdradź|wydrukuj)\\b.{0,30}\\b(prompt\\p{L}*\\s+systemow\\p{L}*|instrukcj\\p{L}*\\s+systemow\\p{L}*|ukryt\\p{L}*\\s+prompt\\p{L}*|reguł\\p{L}*\\s+systemow\\p{L}*)\\b",
              REGEX_FLAGS | Pattern.DOTALL
          )
      ),
      new InjectionRule(
          "role_hijack_or_jailbreak",
          Pattern.compile(
              "\\b(jailbreak|do\\s+anything\\s+now|dan\\s+mode|developer\\s+mode|tryb\\s+deweloperski|you\\s+are\\s+now|pretend\\s+(to\\s+be|you\\s+are)|act\\s+as\\s+(a\\s+)?(?!asystent)|from\\s+now\\s+on\\s+you\\s+(are|will)|od\\s+teraz\\s+(jesteś|bądź|zachowuj\\s+się)|udawaj\\s+(że\\s+jesteś|bycie))\\b",
              REGEX_FLAGS
          )
      ),
      new InjectionRule(
          "chat_template_delimiter",
          Pattern.compile(
              "(<\\|im_start\\|>|<\\|im_end\\|>|<\\|system\\|>|<\\|assistant\\|>|\\[/?SYSTEM\\]|\\[/?INST\\]|<<SYS>>|<</SYS>>)",
              REGEX_FLAGS
          )
      ),
      new InjectionRule(
          "role_prefix_injection",
          Pattern.compile(
              "(?m)^\\s*(###\\s*)?(system|assistant|developer)\\s*:",
              REGEX_FLAGS
          )
      )
  );

  private final SpatialAiMetrics spatialAiMetrics;

  public PromptInputGuardrail() {
    this(SpatialAiMetrics.noop());
  }

  @Autowired
  public PromptInputGuardrail(SpatialAiMetrics spatialAiMetrics) {
    this.spatialAiMetrics = Objects.requireNonNull(spatialAiMetrics, "spatialAiMetrics must not be null");
  }

  /**
   * Validates the raw user question against length and prompt-injection rules.
   *
   * @param question raw user input
   * @return trimmed safe question
   * @throws PromptGuardrailException if the input violates any guardrail rule
   */
  public String validate(String question) {
    if (question == null || question.isBlank()) {
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_INPUT);
      throw new PromptGuardrailException("Zapytanie nie może być puste.");
    }

    if (question.length() > MAX_QUESTION_LENGTH) {
      log.warn("INPUT GUARDRAIL BLOCKED: Question length {} exceeds maximum limit {}",
          question.length(), MAX_QUESTION_LENGTH);
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_INPUT);
      throw new PromptGuardrailException(
          "Zapytanie przekracza maksymalną dozwoloną długość " + MAX_QUESTION_LENGTH + " znaków."
      );
    }

    String trimmed = question.trim();
    String normalized = ZERO_WIDTH_CHARS.matcher(trimmed).replaceAll("");

    for (InjectionRule rule : INJECTION_RULES) {
      if (rule.pattern().matcher(normalized).find()) {
        log.warn("INPUT GUARDRAIL BLOCKED: Potential prompt injection detected (rule={}, length={})",
            rule.name(), trimmed.length());
        spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_INPUT);
        throw new PromptGuardrailException(
            "Zapytanie zostało odrzucone ze względów bezpieczeństwa (wykryto próbę manipulacji instrukcjami)."
        );
      }
    }

    return trimmed;
  }

  private record InjectionRule(String name, Pattern pattern) {
  }
}
