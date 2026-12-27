package pl.apiraszewski.app.teryt.ai.tool;

import java.util.List;
import java.util.Locale;

/** Checks parameters given by the model. The messages go back to it, so that it can correct the call. */
final class ToolParameters {

  private ToolParameters() {
  }

  static <T extends Enum<T>> T parseEnum(Class<T> type, String value, String parameter) {
    try {
      return Enum.valueOf(type, value == null ? "" : value.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Parametr %s musi mieć jedną z wartości: %s"
          .formatted(parameter, List.of(type.getEnumConstants())), e);
    }
  }
}
