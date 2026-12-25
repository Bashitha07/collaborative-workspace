package com.workspace.app.dto;

import com.workspace.app.model.TaskPriority;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Inbound body for a partial task update ({@code PATCH /api/tasks/{id}}).
 *
 * <p>Every field is optional. A {@code null} field means "leave unchanged",
 * not "clear the value". {@code isCompleted} is a boxed {@code Boolean} so a
 * client can mark a task complete or incomplete without touching other fields.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class UpdateTaskRequest {
    /** New title, or {@code null} to keep the current one. */
    @Size(max = 200, message = "Task title cannot exceed 200 characters")
    private String title;
    /** New description, or {@code null} to keep the current one. */
    @Size(max = 5000, message = "Task description cannot exceed 5000 characters")
    private String description;
    /** New priority, or {@code null} to keep the current one. */
    private TaskPriority priority;
    /** New assignee UUID, or {@code null} to keep the current one. */
    private UUID assigneeId;
    /** New due date, or {@code null} to keep the current one. */
    private OffsetDateTime dueDate;
    /** New completion flag, or {@code null} to keep the current one. */
    private Boolean isCompleted;
}
