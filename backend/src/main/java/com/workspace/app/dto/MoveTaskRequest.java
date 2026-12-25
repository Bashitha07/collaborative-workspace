package com.workspace.app.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Inbound body for drag-and-drop reordering of a task
 * ({@code POST /api/tasks/{id}/move}).
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class MoveTaskRequest {
    /** Destination list UUID. Must not be {@code null}. */
    @NotNull(message = "Target list ID is required")
    private UUID targetListId;
    /** Zero-based index in the destination list. Must not be {@code null}. */
    @NotNull(message = "New position is required")
    private Integer newPosition;
}
