package com.workspace.app.dto;

import com.workspace.app.model.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Inbound body for {@code POST /api/tasks}.
 *
 * <p>Priority defaults to {@code MEDIUM} when the client omits it.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class CreateTaskRequest {
    /** Parent list. Must not be {@code null}. */
    @NotNull(message = "List ID is required")
    private UUID listId;
    /** Task title. Must not be blank and at most 200 characters. */
    @NotBlank(message = "Task title cannot be blank")
    @Size(max = 200, message = "Task title cannot exceed 200 characters")
    private String title;
    /** Optional Markdown description. May be {@code null}, at most 5000 characters. */
    @Size(max = 5000, message = "Task description cannot exceed 5000 characters")
    private String description;
    /** Priority level. Defaults to {@code MEDIUM} when not sent. */
    private TaskPriority priority = TaskPriority.MEDIUM;
    /** Optional assignee UUID. May be {@code null}. */
    private UUID assigneeId;
    /** Optional due date. May be {@code null}. */
    private OffsetDateTime dueDate;
}
