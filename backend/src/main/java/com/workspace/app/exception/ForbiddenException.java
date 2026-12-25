package com.workspace.app.exception;

/**
 * Thrown when a member has a valid role but the role is not allowed to do the
 * action, for example a {@code VIEWER} trying to create a task.
 *
 * <p>The global exception handler maps this exception to
 * {@code 403 Forbidden}.
 *
 * @since 1.0.0
 */
public class ForbiddenException extends RuntimeException {

    /**
     * Creates the exception with a client-safe message.
     *
     * @param message text shown to the client. Must not contain internal
     *                details such as SQL or stack traces.
     */
    public ForbiddenException(String message) {
        super(message);
    }
}
