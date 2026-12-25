package com.workspace.app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Inbound body for {@code POST /api/boards}.
 *
 * <p>Only the name is required. The description is optional. A controller
 * parameter must use {@code @Valid} so these rules run before the service.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class CreateBoardRequest {
    /** Parent workspace. Must not be {@code null}. */
    @NotNull(message = "Workspace ID is required")
    private UUID workspaceId;
    /** Board title. Must not be blank and at most 120 characters. */
    @NotBlank(message = "Board name cannot be blank")
    @Size(max = 120, message = "Board name cannot exceed 120 characters")
    private String name;
    /** Optional description. May be {@code null}, at most 500 characters. */
    @Size(max = 500, message = "Board description cannot exceed 500 characters")
    private String description;
}
