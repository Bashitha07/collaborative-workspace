package com.workspace.app.exception;

import com.workspace.app.dto.ApiErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.OffsetDateTime;

/**
 * GlobalExceptionHandler — turns service and validation failures into the
 * standard {@link ApiErrorResponse} JSON body.
 *
 * <p>Architectural responsibility: keep controllers free of error-formatting
 * code. Each handler picks the HTTP status and a message that is safe to show
 * to the user. Internal details are logged, not returned.
 *
 * <p>Thread safety: Spring creates one instance and calls it from many request
 * threads. The class has no mutable fields; the logger is thread-safe.
 *
 * @since 1.0.0
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Maps a missing resource or a non-member caller to {@code 404}.
     *
     * @param ex the exception raised by the service layer.
     * @return {@code 404 Not Found} with the exception message.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Maps a role that is not allowed to do the action to {@code 403}.
     *
     * @param ex the exception raised by the service layer.
     * @return {@code 403 Forbidden} with the exception message.
     */
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiErrorResponse> handleForbidden(ForbiddenException ex) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /**
     * Maps a request body that fails Bean Validation to {@code 400}.
     *
     * <p>Returns the first field error message, for example the name rule
     * that failed. Field names are added so the client can point to the
     * offending input.
     *
     * @param ex the validation exception raised by Spring MVC.
     * @return {@code 400 Bad Request} with the first validation message.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .orElse("Request body is not valid.");
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Maps a business rule rejection from the service layer to {@code 400}.
     *
     * @param ex the exception raised by the service layer.
     * @return {@code 400 Bad Request} with the exception message.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(IllegalArgumentException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Maps a missing or malformed JSON request body to {@code 400}.
     *
     * @param ex the parse exception raised by Spring MVC.
     * @return {@code 400 Bad Request} with a fixed, safe message.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        log.debug("Unreadable request body: {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Request body is missing or is not valid JSON.");
    }

    /**
     * Builds the standard error response.
     *
     * @param status  HTTP status to send.
     * @param message client-safe message to show.
     * @return the response entity with status and JSON body.
     */
    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message) {
        ApiErrorResponse body = new ApiErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                OffsetDateTime.now()
        );
        return ResponseEntity.status(status).body(body);
    }
}
