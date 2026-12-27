package pl.apiraszewski.app.teryt.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestBodyLimitFilterTest {

  private final RequestBodyLimitFilter filter = new RequestBodyLimitFilter();
  private final FilterChain readBody = (request, response) -> request.getInputStream().readAllBytes();

  @Test
  void rejectsTooLargeBodyByItsDeclaredLength() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request("application/json", RequestBodyLimitFilter.MAX_BODY_BYTES + 1, false), response,
        (request, unused) -> {
          throw new AssertionError("must not be called");
        });

    assertThat(response.getStatus()).isEqualTo(413);
  }

  @Test
  void stopsReadingChunkedBodyAfterTheLimit() throws Exception {
    MockHttpServletRequest tooLarge = request("application/json", RequestBodyLimitFilter.MAX_BODY_BYTES + 1, true);
    assertThatThrownBy(() -> filter.doFilter(tooLarge, new MockHttpServletResponse(), readBody)).isInstanceOf(IOException.class);

    filter.doFilter(request("application/json", RequestBodyLimitFilter.MAX_BODY_BYTES, true), new MockHttpServletResponse(), readBody);
  }

  @Test
  void leavesFileUploadsToTheirOwnLimit() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request("multipart/form-data; boundary=x", RequestBodyLimitFilter.MAX_BODY_BYTES + 1, false), response, readBody);

    assertThat(response.getStatus()).isEqualTo(200);
  }

  private static MockHttpServletRequest request(String contentType, int bytes, boolean chunked) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/verify-address") {
      @Override
      public long getContentLengthLong() {
        return chunked ? -1 : super.getContentLengthLong();
      }
    };
    request.setContentType(contentType);
    request.setContent(new byte[bytes]);
    return request;
  }
}
