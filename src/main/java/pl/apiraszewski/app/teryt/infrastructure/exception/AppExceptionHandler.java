package pl.apiraszewski.app.teryt.infrastructure.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RequiredArgsConstructor
@Slf4j
@ControllerAdvice
public class AppExceptionHandler {

    /** SQL state of PostgreSQL for text that it cannot store, such as the NUL character. */
    private static final String INVALID_CHARACTER = "22021";

    private static final Set<String> SENSITIVE_HEADERS = Set.of(
            "authorization",
            "proxy-authorization",
            "cookie",
            "set-cookie",
            "x-api-key"
    );
    private static final List<String> REDACTED_VALUE = List.of("[REDACTED]");

    private final MessageSource messageSource;

    @ExceptionHandler({RollbackException.class})
    public ResponseEntity<ErrorResponse> handleRollbackException(RollbackException exception, HttpServletRequest request, Locale locale) {
        UUID uuid = UUID.randomUUID();
        logClientError(exception, request, uuid);
        String message = this.getMessage(exception.getCode(), exception.getMessage(), locale);
        return getStatus(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(exception.getCode(), message, uuid));
    }

    @ExceptionHandler({NoRollbackException.class})
    public ResponseEntity<ErrorResponse> handleNoRollbackException(NoRollbackException exception, HttpServletRequest request, Locale locale) {
        UUID uuid = UUID.randomUUID();
        logClientError(exception, request, uuid);
        String message = this.getMessage(exception.getCode(), exception.getMessage(), locale);
        return getStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new ErrorResponse(exception.getCode(), message, uuid));
    }

    @ExceptionHandler({NoSuchElementException.class})
    public ResponseEntity<ErrorResponse> handleException(NoSuchElementException exception, HttpServletRequest request) {
        return reject(HttpStatus.NOT_FOUND, this.getMessage(exception.getMessage(), "Not found"), exception, request);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class})
    public ResponseEntity<ErrorResponse> handleException(MethodArgumentNotValidException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, exception.getBindingResult().getAllErrors().stream()
                .map(this::getErrorMessage)
                .collect(Collectors.joining(", ")), exception, request);
    }

    @ExceptionHandler({HandlerMethodValidationException.class})
    public ResponseEntity<ErrorResponse> handleException(HandlerMethodValidationException exception, HttpServletRequest request) {
        UUID uuid = UUID.randomUUID();
        logClientError(exception, request, uuid);
        final HttpStatus statusCode = HttpStatus.BAD_REQUEST;
        String message = exception.getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(m -> m != null && !m.isBlank())
                .collect(Collectors.joining(", "));
        return getStatus(statusCode)
                .body(new ErrorResponse(statusCode.value(), this.getMessage(message.isEmpty() ? null : message, "Validation failed"), uuid));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleException(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, "Invalid parameter: " + exception.getName(), exception, request);
    }

    @ExceptionHandler({MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> handleException(MissingServletRequestParameterException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, "Missing required parameter: " + exception.getParameterName(), exception, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleException(HttpMessageNotReadableException exception, HttpServletRequest request) {
        // the message of the exception names classes of the application
        return reject(HttpStatus.BAD_REQUEST, "Request body is missing or malformed", exception, request);
    }

    @ExceptionHandler({ConstraintViolationException.class})
    public ResponseEntity<ErrorResponse> handleException(ConstraintViolationException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, exception.getConstraintViolations().stream()
                .map(this::getErrorMessage)
                .collect(Collectors.joining(", ")), exception, request);
    }

    /** Tomcat could not read the parameters, for example because one has no name. */
    @ExceptionHandler({InvalidParameterException.class})
    public ResponseEntity<ErrorResponse> handleException(InvalidParameterException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, "Invalid request parameters", exception, request);
    }

    @ExceptionHandler({DataAccessException.class})
    public ResponseEntity<ErrorResponse> handleException(DataAccessException exception, HttpServletRequest request) {
        if (NestedExceptionUtils.getMostSpecificCause(exception) instanceof SQLException cause && INVALID_CHARACTER.equals(cause.getSQLState())) {
            return reject(HttpStatus.BAD_REQUEST, "Request contains a character that is not allowed", exception, request);
        }
        return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", exception, request);
    }

    @ExceptionHandler({IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> handleException(IllegalArgumentException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, this.getMessage(exception.getMessage(), "Illegal argument"), exception, request);
    }

    @ExceptionHandler({BindException.class})
    public ResponseEntity<ErrorResponse> handleException(BindException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, exception.getBindingResult().getAllErrors().stream()
                .map(this::getErrorMessage)
                .collect(Collectors.joining(", ")), exception, request);
    }

    @ExceptionHandler({SecurityException.class})
    public ResponseEntity<ErrorResponse> handleException(SecurityException exception, HttpServletRequest request) {
        return reject(HttpStatus.FORBIDDEN, this.getMessage(exception.getMessage(), "Forbidden"), exception, request);
    }

    @ExceptionHandler({ YearDataNotExistsException.class})
    public ResponseEntity<ErrorResponse> handleException(YearDataNotExistsException exception, HttpServletRequest request) {
        return reject(HttpStatus.NOT_FOUND, this.getMessage(exception.getMessage(), "Data for the specified year does not exist"), exception, request);
    }

    @ExceptionHandler({ReindexInProgressException.class})
    public ResponseEntity<ErrorResponse> handleException(ReindexInProgressException exception, HttpServletRequest request) {
        return reject(HttpStatus.CONFLICT, this.getMessage(exception.getMessage(), "Reindexing is already in progress"), exception, request);
    }

    @ExceptionHandler({ImportInProgressException.class})
    public ResponseEntity<ErrorResponse> handleException(ImportInProgressException exception, HttpServletRequest request) {
        return reject(HttpStatus.CONFLICT, exception.getMessage(), exception, request);
    }

    @ExceptionHandler({ImportRejectedException.class})
    public ResponseEntity<ErrorResponse> handleException(ImportRejectedException exception, HttpServletRequest request) {
        return reject(HttpStatus.CONFLICT, exception.getMessage(), exception, request);
    }

    @ExceptionHandler({SourceUnavailableException.class})
    public ResponseEntity<ErrorResponse> handleException(SourceUnavailableException exception, HttpServletRequest request) {
        return fail(HttpStatus.BAD_GATEWAY, exception.getMessage(), exception, request);
    }

    @ExceptionHandler({NewerYearImportedException.class})
    public ResponseEntity<ErrorResponse> handleException(NewerYearImportedException exception, HttpServletRequest request) {
        return reject(HttpStatus.CONFLICT, exception.getMessage(), exception, request);
    }

    @ExceptionHandler({PromptGuardrailException.class})
    public ResponseEntity<ErrorResponse> handleException(PromptGuardrailException exception, HttpServletRequest request) {
        return reject(HttpStatus.BAD_REQUEST, this.getMessage(exception.getMessage(), "Request rejected by AI input guardrail"), exception, request);
    }

    @ExceptionHandler({RateLimitExceededException.class})
    public ResponseEntity<ErrorResponse> handleException(RateLimitExceededException exception, HttpServletRequest request) {
        UUID uuid = UUID.randomUUID();
        logClientError(exception, request, uuid);
        final HttpStatus statusCode = HttpStatus.TOO_MANY_REQUESTS;
        String message = this.getMessage(exception.getMessage(), "Too many requests");
        return getStatus(statusCode)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.getRetryAfterSeconds()))
                .body(new ErrorResponse(statusCode.value(), message, uuid));
    }

    @ExceptionHandler({AiServiceUnavailableException.class})
    public ResponseEntity<ErrorResponse> handleException(AiServiceUnavailableException exception, HttpServletRequest request) {
        return fail(HttpStatus.SERVICE_UNAVAILABLE, this.getMessage(exception.getMessage(), AiServiceUnavailableException.DEFAULT_SAFE_MESSAGE), exception, request);
    }

    /**
     * Fallback for everything without a dedicated handler. Exceptions raised by Spring MVC itself (unknown path, wrong
     * method or content type, missing multipart file...) carry their own status and headers, which are kept.
     */
    @ExceptionHandler({Exception.class})
    public ResponseEntity<ErrorResponse> handleException(Exception exception, HttpServletRequest request) {
        if (exception instanceof org.springframework.web.ErrorResponse springError) {
            return handleSpringError(exception, springError, request);
        }
        return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", exception, request);
    }

    private ResponseEntity<ErrorResponse> handleSpringError(Exception exception, org.springframework.web.ErrorResponse springError,
                                                            HttpServletRequest request) {
        UUID uuid = UUID.randomUUID();
        final HttpStatusCode statusCode = springError.getStatusCode();
        String message = Optional.ofNullable(HttpStatus.resolve(statusCode.value())).map(HttpStatus::getReasonPhrase).orElse("Error");
        if (statusCode.is4xxClientError()) {
            logClientError(exception, request, uuid);
            message = this.getMessage(springError.getBody().getDetail(), message);
        } else {
            logError(exception, request, uuid);
        }
        return ResponseEntity.status(statusCode)
                .headers(springError.getHeaders())
                .body(new ErrorResponse(statusCode.value(), message, uuid));
    }

    /**
     * Logs a server-side failure with its stack trace.
     */
    private void logError(Exception exception, HttpServletRequest request, UUID uuid) {
        log.error("UUID: {}, {}", uuid, describeRequest(request), exception);
    }

    /**
     * Logs a request rejected because of the client. The stack trace is available at DEBUG level only.
     */
    private void logClientError(Exception exception, HttpServletRequest request, UUID uuid) {
        log.warn("UUID: {}, {}, {}: {}", uuid, describeRequest(request), exception.getClass().getSimpleName(),
                sanitizeForLog(exception.getMessage()));
        log.debug("UUID: {}", uuid, exception);
    }

    private String describeRequest(HttpServletRequest request) {
        final Map<String, List<String>> headers = Collections.list(request.getHeaderNames())
                .stream()
                .collect(Collectors.toMap(
                        this::sanitizeForLog,
                        h -> SENSITIVE_HEADERS.contains(h.toLowerCase(Locale.ROOT))
                                ? REDACTED_VALUE
                                : Collections.list(request.getHeaders(h)).stream()
                                        .map(this::sanitizeForLog)
                                        .toList(),
                        (existing, replacement) -> existing
                ));
        String content = "";
        if (request instanceof ContentCachingRequestWrapper contentCachingRequestWrapper && log.isDebugEnabled()) {
            content = sanitizeForLog(new String(contentCachingRequestWrapper.getContentAsByteArray(), StandardCharsets.UTF_8));
        }
        return "method: %s, URI: %s, headers: %s, content: %s".formatted(
                request.getMethod(), sanitizeForLog(request.getRequestURI()), headers, content);
    }

    private String sanitizeForLog(String value) {
        return value == null ? null : value.replaceAll("[\\r\\n\\t]", "_");
    }

    private String getErrorMessage(ConstraintViolation<?> error) {
        return error.getMessage();
    }

    private String getErrorMessage(ObjectError error) {
        if (error instanceof FieldError err) {
            return err.getField() + ": " + err.getDefaultMessage();
        }
        return error.getObjectName() + ": " + error.getDefaultMessage();
    }

    private String getMessage(String message, String defaultMessage) {
        return Optional.ofNullable(message).orElse(defaultMessage);
    }

    private String getMessage(int errorCode, String message, Locale locale, String... params) {
        return this.getMessage(errorCode, message, "Undefined error", locale, params);
    }

    private String getMessage(int errorCode, String message, String defaultMessage, Locale locale, String... params) {
        try {
            return this.messageSource.getMessage("errorCode." + errorCode, params, locale);
        } catch (Exception e) {
            return Optional.ofNullable(message).orElse(defaultMessage);
        }
    }

    /** Response to an error of the client. */
    private ResponseEntity<ErrorResponse> reject(HttpStatus status, String message, Exception exception, HttpServletRequest request) {
        UUID uuid = UUID.randomUUID();
        logClientError(exception, request, uuid);
        return getStatus(status).body(new ErrorResponse(status.value(), message, uuid));
    }

    /** Response to an error of the server or of a service that it uses. */
    private ResponseEntity<ErrorResponse> fail(HttpStatus status, String message, Exception exception, HttpServletRequest request) {
        UUID uuid = UUID.randomUUID();
        logError(exception, request, uuid);
        return getStatus(status).body(new ErrorResponse(status.value(), message, uuid));
    }

    private ResponseEntity.BodyBuilder getStatus(HttpStatus statusCode) {
        return ResponseEntity
            .status(statusCode);
    }
}
