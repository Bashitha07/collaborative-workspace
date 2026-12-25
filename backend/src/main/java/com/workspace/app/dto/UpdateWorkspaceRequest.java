package com.workspace.app.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Inbound body for a partial workspace update
 * ({@code PATCH /api/workspaces/{id}}).
 *
 * <p>A {@code null} field means "leave unchanged". Sending an empty
 * description clears it.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class UpdateWorkspaceRequest {
    /** New name, or {@code null} to keep the current one. */
    @Size(max = 120, message = "Workspace name cannot exceed 120 characters")
    private String name;
    /** New description, or {@code null} to keep the current one. */
    @Size(max = 500, message = "Workspace description cannot exceed 500 characters")
    private String description;
}
