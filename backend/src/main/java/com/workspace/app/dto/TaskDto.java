package com.workspace.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.workspace.app.model.TaskPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Outbound view of a task (Kanban card).
 *
 * <p>The description holds raw Markdown; the client renders it. {@code dueDate}
 * is optional and may be {@code null}. {@code assigneeId} may be {@code null}
 * for unassigned tasks.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaskDto {
    /** Primary key of the task. */
    private UUID id;
    /** UUID of the list that holds the task. */
    private UUID listId;
    /** Task title shown on the card. */
    private String title;
    /** Raw Markdown description. May be {@code null}. */
    private String description;
    /** Priority level: LOW, MEDIUM, HIGH or CRITICAL. */
    private TaskPriority priority;
    /** Sort position inside the list. Lower values come first. */
    private int position;
    /** UUID of the assigned user, or {@code null} when unassigned. */
    private UUID assigneeId;
    /** Optional due time with UTC offset. May be {@code null}. */
    private OffsetDateTime dueDate;
    /** True when the task is closed. */
    @JsonProperty("isCompleted")
    private boolean isCompleted;
    /** Creation time of the task. */
    private OffsetDateTime createdAt;
    /** Time of the last update to the task. */
    private OffsetDateTime updatedAt;
}
