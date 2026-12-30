package pl.apiraszewski.app.teryt.ai.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Hides internals such as SQL in tool errors. The model may repeat an error to the user and MCP sends it to the client,
 * so only messages of the tools about wrong parameters or missing years are passed on.
 */
@Slf4j
@RequiredArgsConstructor
public final class SafeToolCallback implements ToolCallback {

  public static final String ERROR_MESSAGE = "Nie udało się wykonać narzędzia z tymi parametrami.";

  private final ToolCallback delegate;

  /** @param toolObjects objects with {@code @Tool} methods */
  public static List<ToolCallback> from(Object... toolObjects) {
    return Arrays.stream(ToolCallbacks.from(toolObjects)).<ToolCallback>map(SafeToolCallback::new).toList();
  }

  @Override
  public ToolDefinition getToolDefinition() {
    return delegate.getToolDefinition();
  }

  @Override
  public ToolMetadata getToolMetadata() {
    return delegate.getToolMetadata();
  }

  @Override
  public String call(String toolInput) {
    return callSafely(() -> delegate.call(toolInput));
  }

  @Override
  public String call(String toolInput, @Nullable ToolContext toolContext) {
    return callSafely(() -> delegate.call(toolInput, toolContext));
  }

  private String callSafely(Supplier<String> toolCall) {
    try {
      return toolCall.get();
    } catch (RuntimeException e) {
      if (e instanceof ToolExecutionException
          && (e.getCause() instanceof IllegalArgumentException || e.getCause() instanceof YearDataNotExistsException)) {
        throw e;
      }
      log.error("Tool {} failed", getToolDefinition().name(), e);
      throw new ToolExecutionException(getToolDefinition(), new IllegalStateException(ERROR_MESSAGE));
    }
  }
}
