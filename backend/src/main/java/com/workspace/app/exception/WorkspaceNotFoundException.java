package com.workspace.app.exception;

/**
 * Thrown when a workspace does not exist or the caller is not a member of it.
 *
 * <p>Both cases share one exception on purpose: a non-member must get the
 * same {@code 404} answer as a missing workspace, so the API does not reveal
 * which workspace IDs exist. The global exception handler maps this exception
 * to {@code 404 Not Found}.
 *
 * @since 1.0.0
 */
public class WorkspaceNotFoundException extends ResourceNotFoundException {

    /**
     * Creates the exception with a client-safe message.
     *
     * @param message text shown to the client. Must not contain internal
     *                details such as SQL or stack traces.
     */
    public WorkspaceNotFoundException(String message) {
        super(message);
    }
}
