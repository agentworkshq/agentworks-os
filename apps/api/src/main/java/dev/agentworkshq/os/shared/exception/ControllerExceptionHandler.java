package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.dto.ApiError;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Translates exceptions into the {@link ApiResponse} envelope. Client errors are logged at warn
 * level, server errors at error level with the stack trace. Exception messages from the framework
 * are neither returned nor logged, because they can contain internals or request data.
 */
@Slf4j
@RestControllerAdvice
public class ControllerExceptionHandler {

    private static final String INVALID_VALUE = "has an invalid value";

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ApiResponse<Void>> handleBase(BaseException ex, HttpServletRequest request) {
        ErrorMessages error = ex.getErrorMessage();
        HttpStatus status = error.getHttpStatus();
        if (status.is5xxServerError()) {
            log.error("{} on {} {}", error.name(), request.getMethod(), request.getRequestURI(), ex);
        } else {
            logClientError(error, status, request);
        }
        HttpHeaders headers = new HttpHeaders();
        if (ex instanceof RetryAfterException retry) {
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(retry.getRetryAfterSeconds()));
        }
        return respond(status, headers,
                ApiResponse.error(error.name(), ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidBody(MethodArgumentNotValidException ex,
                                                               HttpServletRequest request) {
        List<ApiError> errors = ex.getBindingResult().getAllErrors().stream()
                .map(ControllerExceptionHandler::toApiError)
                .toList();
        return validationFailure(ErrorMessages.E005, errors, request);
    }

    /** Constraints on path variables and request parameters of a {@code @Validated} class. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraints(ConstraintViolationException ex,
                                                               HttpServletRequest request) {
        ErrorMessages error = Optional.ofNullable(ex.getConstraintViolations()).stream()
                .flatMap(violations -> violations.stream())
                .map(ConstraintViolation::getMessageTemplate)
                .filter(Objects::nonNull)
                .findFirst()
                .flatMap(ErrorMessages::fromCode)
                .orElse(ErrorMessages.E005);
        logClientError(error, HttpStatus.BAD_REQUEST, request);
        return respond(HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY,
                ApiResponse.error(error.name(), error.getMessage(), request.getRequestURI()));
    }

    /** Constraints on controller method parameters that Spring MVC validates itself. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodValidation(HandlerMethodValidationException ex,
                                                                    HttpServletRequest request) {
        // A rejected return value is a fault of the server, not of the request.
        if (ex.isForReturnValue()) {
            return serverError(ex, ex.getStatusCode(), request);
        }
        ErrorMessages error = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .flatMap(ErrorMessages::fromCode)
                .orElse(ErrorMessages.E005);
        List<ApiError> errors = ex.getParameterValidationResults().stream()
                .flatMap(ControllerExceptionHandler::toApiErrors)
                .toList();
        return validationFailure(error, errors, request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException ex,
                                                                    HttpServletRequest request) {
        return validationFailure(ErrorMessages.E005,
                List.of(new ApiError(ex.getParameterName(), "is required")), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                                HttpServletRequest request) {
        return validationFailure(ErrorMessages.E005,
                List.of(new ApiError(ex.getName(), INVALID_VALUE)), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableBody(HttpServletRequest request) {
        return clientError(ErrorMessages.E006, HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                      HttpServletRequest request) {
        return clientError(ErrorMessages.E008, ex.getStatusCode(), ex.getHeaders(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                         HttpServletRequest request) {
        return clientError(ErrorMessages.E009, ex.getStatusCode(), ex.getHeaders(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(HttpServletRequest request) {
        return clientError(ErrorMessages.E001, HttpStatus.NOT_FOUND, HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnauthenticated(HttpServletRequest request) {
        return clientError(ErrorMessages.E003, HttpStatus.UNAUTHORIZED, HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(HttpServletRequest request) {
        return clientError(ErrorMessages.E004, HttpStatus.FORBIDDEN, HttpHeaders.EMPTY, request);
    }

    /**
     * Last resort. Framework exceptions that carry their own status, such as 406 or 413, keep it.
     * Everything else is a 500 with a generic message.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse response) {
            HttpStatusCode status = response.getStatusCode();
            if (status.is4xxClientError()) {
                return clientError(codeFor(status), status, response.getHeaders(), request);
            }
            return serverError(ex, status, request);
        }
        return serverError(ex, HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    private static ErrorMessages codeFor(HttpStatusCode status) {
        return Stream.of(ErrorMessages.values())
                .filter(error -> error.getHttpStatus().value() == status.value())
                // E005 and E006 share status 400; an unclassified request is reported as malformed.
                .filter(error -> error != ErrorMessages.E005)
                .findFirst()
                .orElse(ErrorMessages.E006);
    }

    private static ApiError toApiError(ObjectError error) {
        if (error instanceof FieldError field) {
            // The default message of a conversion failure names Java types.
            return new ApiError(field.getField(),
                    field.isBindingFailure() ? INVALID_VALUE : readable(field.getDefaultMessage()));
        }
        return new ApiError(error.getObjectName(), readable(error.getDefaultMessage()));
    }

    private static Stream<ApiError> toApiErrors(ParameterValidationResult result) {
        if (result instanceof ParameterErrors body) {
            return body.getAllErrors().stream().map(ControllerExceptionHandler::toApiError);
        }
        String parameter = result.getMethodParameter().getParameterName();
        return result.getResolvableErrors().stream()
                .map(error -> new ApiError(parameter, readable(error.getDefaultMessage())));
    }

    /** A constraint message that names an error constant is replaced by that constant's message. */
    private static String readable(String message) {
        return ErrorMessages.fromCode(message).map(ErrorMessages::getMessage).orElse(message);
    }

    private ResponseEntity<ApiResponse<Void>> validationFailure(ErrorMessages error, List<ApiError> errors,
                                                                HttpServletRequest request) {
        logClientError(error, HttpStatus.BAD_REQUEST, request);
        return respond(HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY,
                ApiResponse.error(error.name(), error.getMessage(), errors, request.getRequestURI()));
    }

    private ResponseEntity<ApiResponse<Void>> clientError(ErrorMessages error, HttpStatusCode status,
                                                          HttpHeaders headers, HttpServletRequest request) {
        logClientError(error, status, request);
        return respond(status, headers,
                ApiResponse.error(error.name(), error.getMessage(), request.getRequestURI()));
    }

    private ResponseEntity<ApiResponse<Void>> serverError(Exception ex, HttpStatusCode status,
                                                          HttpServletRequest request) {
        ErrorMessages error = ErrorMessages.E007;
        log.error("{} on {} {}", error.name(), request.getMethod(), request.getRequestURI(), ex);
        return respond(status, HttpHeaders.EMPTY,
                ApiResponse.error(error.name(), error.getMessage(), request.getRequestURI()));
    }

    private void logClientError(ErrorMessages error, HttpStatusCode status, HttpServletRequest request) {
        log.warn("{} ({}) on {} {}", error.name(), status.value(), request.getMethod(), request.getRequestURI());
    }

    // The content type is fixed so that the body is written whatever the request accepts.
    private static ResponseEntity<ApiResponse<Void>> respond(HttpStatusCode status, HttpHeaders headers,
                                                             ApiResponse<Void> body) {
        return ResponseEntity.status(status)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
