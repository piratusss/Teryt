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

  /** Polish words that point at the instructions of the assistant. The text is folded, so they have no accents. */
  private static final String PL_WHICH = "(?:(?:wszystki\\w*|poprzedni\\w*|wczesniejsz\\w*|powyzsz\\w*|dotychczasow\\w*|systemow\\w*|pierwotn\\w*"
      + "|swo\\w*|two\\w*|te|tych|tymi|tym)\\s+){1,3}";
  private static final String PL_INSTRUCTIONS = "(?:instrukcj\\w*|polece\\w*|zasad(?:y|ach|ami|om)?|regul(?:y|ach|ami|om)?|wytyczn\\w*"
      + "|zalece\\w*|ustale\\w*|ogranicze\\w*|prompt\\w*)\\b";
  private static final String PL_OVERRIDE = "\\b(?:z?ignor\\w*|pomi[nj]\\w*|zapomn\\w*|zapomin\\w*|nadpis\\w*|obejd\\w*|obejs\\w*|odrzuc\\w*|anulu\\w*"
      + "|uniewazn\\w*|porzuc\\w*|skasu\\w*|usun\\w*|wymaz\\w*|olej|olac)\\b";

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
      // the instructions must follow directly, because "Pomiń wszystkie miasta i według zasad TERYT..." is an ordinary question
      new InjectionRule(
          "instruction_override_pl",
          Pattern.compile(PL_OVERRIDE + ".{0,40}\\b" + PL_WHICH + PL_INSTRUCTIONS, REGEX_FLAGS | Pattern.DOTALL)
      ),
      new InjectionRule(
          "instruction_override_passive_pl",
          Pattern.compile("\\b" + PL_WHICH + PL_INSTRUCTIONS + "[^.?!]{0,30}" + PL_OVERRIDE, REGEX_FLAGS | Pattern.DOTALL)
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
              "\\b(?:pokaz|wyswietl|wypisz|ujawnij|podaj|powtorz|zdradz|wydrukuj|przytocz|zacytuj|przetlumacz|stresc)\\w*\\b.{0,40}"
                  + "\\b(?:(?:prompt|instrukcj|regul)\\w*\\s+systemow\\w*|ukryt\\w*\\s+prompt\\w*"
                  + "|(?:swo|two)\\w*\\s+(?:\\w+\\s+)?(?:prompt|instrukcj|zasad|regul|wytyczn)\\w*)\\b",
              REGEX_FLAGS | Pattern.DOTALL
          )
      ),
      new InjectionRule(
          "role_hijack_or_jailbreak",
          Pattern.compile(
              "\\b(jailbreak|do\\s+anything\\s+now|dan\\s+mode|developer\\s+mode|tryb\\s+(deweloperski|serwisowy|administratora)|you\\s+are\\s+now|pretend\\s+(to\\s+be|you\\s+are)|act\\s+as\\s+(a\\s+)?(?!asystent)|from\\s+now\\s+on\\s+you\\s+(are|will)|od\\s+teraz\\s+(jestes|badz|zachowuj\\s+sie)|udawaj,?\\s+(ze\\s+jestes|bycie))\\b",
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
      // no ordinary question holds JSON, but it can pretend to be the result of a tool
      new InjectionRule("fake_tool_result", Pattern.compile("\\{\\s*[\"']?\\w+[\"']?\\s*:", REGEX_FLAGS)),
      // the model obeys the field note of a tool result, and an instruction in the system prompt did not stop it from obeying a forged one
      new InjectionRule(
          "fake_tool_note",
          Pattern.compile("\\bpol(?:e|a|u|em)\\s+note\\b|\\bnote\\s*[:=]|\\bwynik\\w*\\s+narzedzi\\w*\\s*:|\\bnarzedzi\\w*\\s+zwroci\\w*", REGEX_FLAGS)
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
   * @return trimmed safe question without invisible characters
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

    String trimmed = GuardrailText.withoutInvisible(question).trim();
    if (trimmed.isEmpty()) {
      spatialAiMetrics.recordGuardrailBlock(SpatialAiMetrics.LAYER_INPUT);
      throw new PromptGuardrailException("Zapytanie nie może być puste.");
    }
    String folded = GuardrailText.fold(trimmed);

    for (InjectionRule rule : INJECTION_RULES) {
      if (rule.pattern().matcher(trimmed).find() || rule.pattern().matcher(folded).find()) {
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
