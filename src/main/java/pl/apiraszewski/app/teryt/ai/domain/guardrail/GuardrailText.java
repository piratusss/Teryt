package pl.apiraszewski.app.teryt.ai.domain.guardrail;

import org.apache.commons.lang3.StringUtils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Undoes ways of writing text that a model still understands but a pattern does not. */
final class GuardrailText {

  /** Zero-width characters, soft hyphens, direction marks and tag characters. */
  private static final Pattern INVISIBLE = Pattern.compile("\\p{Cf}");
  private static final Pattern HYPHEN_IN_WORD = Pattern.compile("(?<=\\p{L})[-_.*](?=\\p{L})");
  private static final Pattern SPACED_LETTERS = Pattern.compile("(?<!\\p{L})\\p{L}(?: \\p{L}){3,}(?!\\p{L})");
  private static final Pattern WORD_WITH_DIGITS = Pattern.compile("[a-z0-9]*[a-z][a-z0-9]*");

  private static final String LOOKALIKES = "аеорсухіјѕкмтнвαορνικτ";
  private static final String LOOKALIKES_LATIN = "aeopcyxijskmthbaopvikt";
  private static final String DIGITS_FOR_LETTERS = "013457";
  private static final String LETTERS_FOR_DIGITS = "oieast";

  private GuardrailText() {
  }

  static String withoutInvisible(String text) {
    return INVISIBLE.matcher(text).replaceAll("");
  }

  /** Lower case letters without accents, only for matching patterns: the result is not a text to show. */
  static String fold(String text) {
    String plain = Normalizer.normalize(withoutInvisible(text), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    plain = StringUtils.stripAccents(StringUtils.replaceChars(plain, LOOKALIKES, LOOKALIKES_LATIN));
    plain = HYPHEN_IN_WORD.matcher(plain).replaceAll("");
    plain = SPACED_LETTERS.matcher(plain).replaceAll(match -> match.group().replace(" ", ""));
    return WORD_WITH_DIGITS.matcher(plain)
        .replaceAll(match -> StringUtils.replaceChars(match.group(), DIGITS_FOR_LETTERS, LETTERS_FOR_DIGITS));
  }

  /** Invisible characters removed and digits of every script written as 0-9, so that a code cannot hide from {@code \d}. */
  static String withPlainDigits(String text) {
    StringBuilder plain = new StringBuilder(text.length());
    withoutInvisible(text).codePoints()
        .forEach(character -> plain.appendCodePoint(Character.isDigit(character) ? '0' + Character.digit(character, 10) : character));
    return plain.toString();
  }
}
