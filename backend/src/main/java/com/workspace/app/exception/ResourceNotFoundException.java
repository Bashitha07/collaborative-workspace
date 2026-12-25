package com.workspace.app.exception;

/**
 * Thrown when a requested resource does not exist or the caller may not see it.
 *
 * <p>A missing row and a row outside the caller's workspaces give the same
 * exception on purpose, so the API does not reveal which IDs exist. The
 * global exception handler maps this exception to {@code 404 Not Found}.
 *
 * @since 1.0.0
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with a client-safe message.
     *
     * @param message text shown to the client. Must not contain internal
     *                details such as SQL or stack traces.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
