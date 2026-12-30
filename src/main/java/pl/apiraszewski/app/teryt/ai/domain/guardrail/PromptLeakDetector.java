package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Recognises an answer that repeats the instructions of the assistant. One matching passage may come from a polite refusal,
 * so it takes passages of two lines, or the names of three tools. A paraphrase or a translation is not recognised.
 */
public final class PromptLeakDetector {

  private static final int PASSAGE_WORDS = 6;
  private static final int MIN_LINES = 2;
  private static final int MIN_TOOL_NAMES = 3;

  private final List<Set<String>> passagesOfLines;
  private final Set<String> toolNames;

  /** @param publicLines beginnings of lines that the assistant may repeat, e.g. to say what it can be asked about */
  public PromptLeakDetector(String systemPrompt, Collection<String> publicLines, Collection<String> toolNames) {
    this.passagesOfLines = systemPrompt.lines()
        .map(String::strip)
        .filter(line -> publicLines.stream().noneMatch(line::startsWith))
        .map(PromptLeakDetector::passages)
        .filter(passages -> !passages.isEmpty())
        .toList();
    this.toolNames = toolNames.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
  }

  public boolean isLeaked(String answer) {
    if (answer == null || answer.isBlank()) {
      return false;
    }
    Set<String> passages = passages(answer);
    long lines = passagesOfLines.stream().filter(line -> line.stream().anyMatch(passages::contains)).limit(MIN_LINES).count();
    Set<String> words = Set.copyOf(words(answer));
    return lines >= MIN_LINES || toolNames.stream().filter(words::contains).count() >= MIN_TOOL_NAMES;
  }

  private static Set<String> passages(String text) {
    List<String> words = words(text);
    Set<String> passages = new HashSet<>();
    for (int start = 0; start + PASSAGE_WORDS <= words.size(); start++) {
      passages.add(String.join(" ", words.subList(start, start + PASSAGE_WORDS)));
    }
    return passages;
  }

  private static List<String> words(String text) {
    return Arrays.stream(GuardrailText.withoutInvisible(text).toLowerCase(Locale.ROOT).split("[^\\p{L}\\d]+"))
        .filter(word -> !word.isEmpty()).toList();
  }
}
