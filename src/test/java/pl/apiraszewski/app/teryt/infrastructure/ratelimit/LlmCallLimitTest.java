package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LlmCallLimitTest {

  @Test
  void rejectsCallWhileAnotherOneRuns() {
    AiRateLimitProperties properties = new AiRateLimitProperties();
    properties.setMaxConcurrentLlmCalls(1);
    properties.setLlmCallsPerDay(2);
    LlmCallLimit limit = new LlmCallLimit(properties);

    String answer = limit.call(() -> {
      assertThatThrownBy(() -> limit.call(() -> "second")).isInstanceOf(RateLimitExceededException.class).hasMessageContaining("inne pytanie");
      return "first";
    });

    assertThat(answer).isEqualTo("first");
    assertThatThrownBy(() -> limit.call(() -> {
      throw new IllegalStateException("failed");
    })).isInstanceOf(IllegalStateException.class);
    // both calls released their place, but used up the daily limit; the rejected one did not count
    assertThatThrownBy(() -> limit.call(() -> "third")).isInstanceOf(RateLimitExceededException.class).hasMessageContaining("dzienny limit");
  }

  @Test
  void allowsParallelCallsByDefault() {
    LlmCallLimit limit = new LlmCallLimit(new AiRateLimitProperties());

    assertThat(limit.call(() -> limit.call(() -> "nested"))).isEqualTo("nested");
  }
}
