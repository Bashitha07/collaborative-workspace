package com.workspace.app.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.OffsetDateTime;

/**
 * Standard error body returned by REST exception handlers.
 *
 * <p>Maps to the same error fields that {@code SupabaseJwtFilter} writes on
 * authentication failure, so clients can parse every error the same way.
 * The class is public because the exception handler in another package
 * builds it.
 *
 * @since 1.0.0
 */
@Getter
@AllArgsConstructor
public class ApiErrorResponse {
    /** HTTP status code, for example 404. */
    private int status;
    /** HTTP reason phrase, for example "Not Found". */
    private String error;
    /** Human-readable message that is safe to show to the user. */
    private String message;
    /** Time the error was produced. */
    private OffsetDateTime timestamp;
}
