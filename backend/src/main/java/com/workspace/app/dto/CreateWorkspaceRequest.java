package com.workspace.app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Inbound body for {@code POST /api/workspaces}.
 *
 * <p>Only the name is required. The description is optional. A controller
 * parameter must use {@code @Valid} so these rules run before the service.
 * The class is public because the controller in another package binds it.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class CreateWorkspaceRequest {
    /** Workspace name. Must not be blank and must not exceed 120 characters. */
    @NotBlank(message = "Workspace name cannot be blank")
    @Size(max = 120, message = "Workspace name cannot exceed 120 characters")
    private String name;
    /** Optional description. May be {@code null} or empty, at most 500 characters. */
    @Size(max = 500, message = "Workspace description cannot exceed 500 characters")
    private String description;
}
