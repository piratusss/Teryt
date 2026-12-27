package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import pl.apiraszewski.app.teryt.infrastructure.config.ApiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiRateLimitInterceptorTest {

  @Test
  void limitsEachClientSeparately() {
    ApiRateLimitProperties properties = new ApiRateLimitProperties();
    properties.setBurst(2);
    properties.setRequestsPerMinute(1);
    ApiRateLimitInterceptor interceptor = new ApiRateLimitInterceptor(properties);

    assertThat(call(interceptor, "10.0.0.1")).isTrue();
    assertThat(call(interceptor, "10.0.0.1")).isTrue();
    assertThatThrownBy(() -> call(interceptor, "10.0.0.1")).isInstanceOf(RateLimitExceededException.class);
    assertThat(call(interceptor, "10.0.0.2")).isTrue();
  }

  private static boolean call(ApiRateLimitInterceptor interceptor, String address) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(address);
    return interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
  }
}
