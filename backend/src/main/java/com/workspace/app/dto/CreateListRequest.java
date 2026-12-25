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
 * Inbound body for {@code POST /api/lists}.
 *
 * <p>A controller parameter must use {@code @Valid} so these rules run before
 * the service.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class CreateListRequest {
    /** Parent board. Must not be {@code null}. */
    @NotNull(message = "Board ID is required")
    private UUID boardId;
    /** List title. Must not be blank and at most 120 characters. */
    @NotBlank(message = "List name cannot be blank")
    @Size(max = 120, message = "List name cannot exceed 120 characters")
    private String name;
}
