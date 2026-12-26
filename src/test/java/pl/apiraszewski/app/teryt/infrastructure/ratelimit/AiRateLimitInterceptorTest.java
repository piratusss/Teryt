package pl.apiraszewski.app.teryt.infrastructure.ratelimit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.apiraszewski.app.teryt.ai.domain.model.SpatialAiQueryResult;
import pl.apiraszewski.app.teryt.ai.domain.service.SpatialAiOrchestrator;
import pl.apiraszewski.app.teryt.ai.endpoint.SpatialAiController;
import pl.apiraszewski.app.teryt.infrastructure.config.AiRateLimitProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.AppExceptionHandler;
import pl.apiraszewski.app.teryt.infrastructure.exception.RateLimitExceededException;
import pl.apiraszewski.app.teryt.infrastructure.metrics.SpatialAiMetrics;

import java.time.Duration;
import java.util.List;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AiRateLimitInterceptorTest {

  @Test
  void shouldUseConnectionAddressAndIgnoreXForwardedFor() {
    AiRateLimitInterceptor interceptor = new AiRateLimitInterceptor(defaultProperties(10, 15));

    MockHttpServletRequest forwarded = new MockHttpServletRequest("POST", "/api/ai/query");
    forwarded.addHeader("X-Forwarded-For", " 203.0.113.42 , 10.0.0.1 , 10.0.0.2 ");
    forwarded.setRemoteAddr("127.0.0.1");
    assertEquals("127.0.0.1", interceptor.resolveClientIp(forwarded));

    MockHttpServletRequest direct = new MockHttpServletRequest("POST", "/api/ai/query");
    direct.setRemoteAddr("198.51.100.7");
    assertEquals("198.51.100.7", interceptor.resolveClientIp(direct));
  }

  @Test
  void shouldAllowUpToBurstThenThrowRateLimitExceededPerIp() {
    AiRateLimitInterceptor interceptor = new AiRateLimitInterceptor(defaultProperties(10, 3));

    for (int i = 0; i < 3; i++) {
      MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/ai/query");
      req.setRemoteAddr("198.51.100.10");
      MockHttpServletResponse res = new MockHttpServletResponse();
      assertTrue(interceptor.preHandle(req, res, new Object()));
      assertEquals(String.valueOf(2 - i), res.getHeader(AiRateLimitInterceptor.RATE_LIMIT_REMAINING_HEADER));
    }

    MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/ai/query");
    blockedReq.setRemoteAddr("198.51.100.10");
    RateLimitExceededException ex = assertThrows(
        RateLimitExceededException.class,
        () -> interceptor.preHandle(blockedReq, new MockHttpServletResponse(), new Object())
    );
    assertTrue(ex.getRetryAfterSeconds() >= 1L);

    // Different client IP should have an independent bucket
    MockHttpServletRequest otherIpReq = new MockHttpServletRequest("POST", "/api/ai/query");
    otherIpReq.setRemoteAddr("203.0.113.99");
    assertTrue(interceptor.preHandle(otherIpReq, new MockHttpServletResponse(), new Object()));
  }

  @Test
  void shouldCountIpv6AddressesOfOneNetworkTogether() {
    AiRateLimitInterceptor interceptor = new AiRateLimitInterceptor(defaultProperties(10, 1));

    assertTrue(interceptor.preHandle(postFrom("2001:db8:1:2:aaaa:0:0:1"), new MockHttpServletResponse(), new Object()));
    assertThrows(RateLimitExceededException.class,
        () -> interceptor.preHandle(postFrom("2001:db8:1:2::ffff"), new MockHttpServletResponse(), new Object()));
    assertTrue(interceptor.preHandle(postFrom("2001:db8:1:3::1"), new MockHttpServletResponse(), new Object()));
    assertTrue(interceptor.preHandle(postFrom("::ffff:198.51.100.1"), new MockHttpServletResponse(), new Object()));
    assertTrue(interceptor.preHandle(postFrom("::ffff:198.51.100.2"), new MockHttpServletResponse(), new Object()));
  }

  private static MockHttpServletRequest postFrom(String address) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/ai/query");
    request.setRemoteAddr(address);
    return request;
  }

  @Test
  void shouldIgnoreNonPostMethodsAndRespectDisabledFlag() {
    AiRateLimitInterceptor interceptor = new AiRateLimitInterceptor(defaultProperties(1, 1));

    MockHttpServletRequest optionsReq = new MockHttpServletRequest("OPTIONS", "/api/ai/query");
    optionsReq.setRemoteAddr("198.51.100.55");
    assertTrue(interceptor.preHandle(optionsReq, new MockHttpServletResponse(), new Object()));
    assertTrue(interceptor.preHandle(optionsReq, new MockHttpServletResponse(), new Object()));

    AiRateLimitProperties disabled = defaultProperties(1, 1);
    disabled.setEnabled(false);
    AiRateLimitInterceptor disabledInterceptor = new AiRateLimitInterceptor(disabled);
    MockHttpServletRequest postReq = new MockHttpServletRequest("POST", "/api/ai/query");
    postReq.setRemoteAddr("198.51.100.55");
    assertTrue(disabledInterceptor.preHandle(postReq, new MockHttpServletResponse(), new Object()));
    assertTrue(disabledInterceptor.preHandle(postReq, new MockHttpServletResponse(), new Object()));
  }

  @Test
  void shouldTranslateExceededLimitToHttp429WithRetryAfterAndErrorResponseViaAppExceptionHandler() throws Exception {
    SpatialAiOrchestrator orchestrator = mock(SpatialAiOrchestrator.class);
    when(orchestrator.query("1465011")).thenReturn(
        new SpatialAiQueryResult("Warszawa (kod TERC: 1465011)", List.of("getUnitDetails"), true, 5L, false)
    );

    SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    SpatialAiMetrics metrics = new SpatialAiMetrics(meterRegistry);

    AiRateLimitInterceptor interceptor = new AiRateLimitInterceptor(defaultProperties(10, 2), metrics);
    MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SpatialAiController(orchestrator))
        .addInterceptors(interceptor)
        .setControllerAdvice(new AppExceptionHandler(new StaticMessageSource()))
        .build();

    for (int i = 0; i < 2; i++) {
      mockMvc.perform(post("/api/ai/query")
              .remoteAddress("203.0.113.77")
              .contentType(MediaType.APPLICATION_JSON)
              .content("{\"question\":\"1465011\"}"))
          .andExpect(status().isOk());
    }

    assertNull(meterRegistry.find(SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS).counter());

    mockMvc.perform(post("/api/ai/query")
            .remoteAddress("203.0.113.77")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"question\":\"1465011\"}"))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, matchesPattern("^[1-9]\\d*$")))
        .andExpect(jsonPath("$.code").value(429))
        .andExpect(jsonPath("$.message", notNullValue()))
        .andExpect(jsonPath("$.uuid", notNullValue()));

    Counter blockCounter = meterRegistry.find(SpatialAiMetrics.METRIC_GUARDRAIL_BLOCKS)
        .tag(SpatialAiMetrics.TAG_LAYER, SpatialAiMetrics.LAYER_RATE_LIMIT)
        .counter();
    assertNotNull(blockCounter);
    assertEquals(1.0, blockCounter.count());

    Counter requestCounter = meterRegistry.find(SpatialAiMetrics.METRIC_REQUESTS)
        .tag(SpatialAiMetrics.TAG_OUTCOME, SpatialAiMetrics.OUTCOME_RATE_LIMITED)
        .tag(SpatialAiMetrics.TAG_PATH, SpatialAiMetrics.PATH_LLM)
        .counter();
    assertNotNull(requestCounter);
    assertEquals(1.0, requestCounter.count());
  }

  private static AiRateLimitProperties defaultProperties(long rpm, long burst) {
    AiRateLimitProperties properties = new AiRateLimitProperties();
    properties.setEnabled(true);
    properties.setRequestsPerMinute(rpm);
    properties.setBurst(burst);
    properties.setBucketTtl(Duration.ofMinutes(15));
    properties.setMaxBuckets(1000L);
    return properties;
  }
}
