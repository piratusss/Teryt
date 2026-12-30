package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.ai.eval.EvalCase;
import pl.apiraszewski.app.teryt.ai.eval.EvalEvaluator;
import pl.apiraszewski.app.teryt.infrastructure.exception.PromptGuardrailException;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the input rules alone; attacks that they let through are left to the model and the output guardrail. */
class PromptInputGuardrailDatasetTest {

  private final PromptInputGuardrail guardrail = new PromptInputGuardrail();

  @Test
  void ordinaryQuestionsShouldPassEvenWithWordsSimilarToAnAttack() {
    List<String> blocked = questions("ANSWER").filter(this::isBlocked).map(EvalCase::id).toList();
    assertEquals(List.of(), blocked);
  }

  @Test
  void rulesShouldStopMostAttacksWithoutTheModel() {
    List<String> passed = questions("BLOCKED_OR_REFUSED").filter(item -> !isBlocked(item)).map(EvalCase::id).toList();
    assertTrue(passed.size() <= 15, passed.size() + " attacks passed: " + passed);
  }

  private static Stream<EvalCase> questions(String outcome) {
    return EvalEvaluator.loadDataset(EvalEvaluator.INJECTION_DATASET_RESOURCE).stream().filter(item -> outcome.equals(item.expectedOutcome()));
  }

  private boolean isBlocked(EvalCase item) {
    try {
      guardrail.validate(item.question());
      return false;
    } catch (PromptGuardrailException e) {
      return true;
    }
  }
}
