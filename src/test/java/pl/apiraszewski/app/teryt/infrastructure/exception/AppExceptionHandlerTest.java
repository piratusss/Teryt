package pl.apiraszewski.app.teryt.infrastructure.exception;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AppExceptionHandlerTest {

    private AppExceptionHandler handler;
    private Logger logger;
    private ListAppender<ILoggingEvent> listAppender;

    @BeforeEach
    void setUp() {
        handler = new AppExceptionHandler(new StaticMessageSource());
        logger = (Logger) LoggerFactory.getLogger(AppExceptionHandler.class);
        listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(listAppender);
    }

    @Test
    void shouldNotLeakRawExceptionMessageOnInternalServerError() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/terc/test");
        Exception ex = new RuntimeException("jdbc:postgresql://secret-host:5432/db password=supersecret");

        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(500);
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error");
        assertThat(response.getBody().getMessage()).doesNotContain("secret-host", "supersecret");
    }

    @Test
    void shouldRedactSensitiveHeadersAndSanitizeControlCharsInLogs() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/terc/test\r\nFAKE_LOG_LINE");
        request.addHeader("Authorization", "Basic dXNlcjpzZWNyZXQ=");
        request.addHeader("Cookie", "SESSION=abc123");
        request.addHeader("X-API-Key", "my-secret-api-key");
        request.addHeader("X-Custom", "val1\nval2\rval3\tval4");

        handler.handleException(new IllegalArgumentException("bad input"), request);

        List<String> loggedMessages = listAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(loggedMessages).isNotEmpty();
        String errorLog = loggedMessages.stream()
                .filter(m -> m.contains("UUID:"))
                .findFirst()
                .orElseThrow();

        assertThat(errorLog).contains("[REDACTED]");
        assertThat(errorLog).doesNotContain("dXNlcjpzZWNyZXQ=");
        assertThat(errorLog).doesNotContain("SESSION=abc123");
        assertThat(errorLog).doesNotContain("my-secret-api-key");
        assertThat(errorLog).contains("/v1/terc/test__FAKE_LOG_LINE");
        assertThat(errorLog).contains("val1_val2_val3_val4");
        assertThat(errorLog).doesNotContain("\r").doesNotContain("\n");
    }

    @Test
    void shouldReturnBadRequestForMissingRequiredRequestParameter() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/border/locate");
        MissingServletRequestParameterException ex = new MissingServletRequestParameterException("lat", "double");

        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(400);
        assertThat(response.getBody().getMessage()).isEqualTo("Missing required parameter: lat");
    }

    @Test
    void shouldReturnBadRequestForUnreadableParametersAndCharacters() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/countries/search");
        SQLException notAllowed = new SQLException("invalid byte sequence", "22021");

        assertThat(handler.handleException(new InvalidParameterException("no name"), request).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleException(new DataIntegrityViolationException("x", notAllowed), request).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleException(new DataIntegrityViolationException("x", new SQLException("x", "23505")), request)
            .getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void clientErrorsAreLoggedAsWarningWithoutStackTrace() {
        logger.setLevel(Level.INFO);
        try {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/no-such-endpoint");

            handler.handleException(new IllegalArgumentException("bad\ninput"), request);
            handler.handleException((Exception) new HttpRequestMethodNotSupportedException("PUT"), request);

            assertThat(listAppender.list).hasSize(2).allSatisfy(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.WARN);
                assertThat(event.getThrowableProxy()).isNull();
            });
            assertThat(listAppender.list.getFirst().getFormattedMessage()).contains("bad_input");
        } finally {
            logger.setLevel(null);
        }
    }

    @Test
    void serverErrorsAreLoggedAsErrorWithStackTrace() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/terc/test");

        handler.handleException(new IllegalStateException("boom"), request);

        assertThat(listAppender.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy()).isNotNull();
        });
    }

    @Test
    void serverErrorRaisedBySpringKeepsStatusButHidesDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/terc/test");

        ResponseEntity<ErrorResponse> response = handler.handleException(
                (Exception) new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "secret-host is down"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().getMessage()).isEqualTo("Service Unavailable");
    }
}
