package com.workspace.app.dto;

import com.workspace.app.model.TaskPriority;
import com.workspace.app.model.WorkspaceRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

// =============================================================================
// WORKSPACE DTOs
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkspaceDto {
    private UUID id;
    private String name;
    private String description;
    private UUID ownerId;
    private OffsetDateTime createdAt;
    private List<WorkspaceMemberDto> members;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class WorkspaceMemberDto {
    private UUID userId;
    private String displayName;
    private String email;
    private WorkspaceRole role;
    private OffsetDateTime joinedAt;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateWorkspaceRequest {
    @NotBlank(message = "Workspace name cannot be blank")
    private String name;
    private String description;
}

// =============================================================================
// BOARD DTOs
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class BoardDto {
    private UUID id;
    private UUID workspaceId;
    private String name;
    private String description;
    private OffsetDateTime createdAt;
    private List<ListDto> lists;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateBoardRequest {
    @NotNull(message = "Workspace ID is required")
    private UUID workspaceId;
    @NotBlank(message = "Board name cannot be blank")
    private String name;
    private String description;
}

// =============================================================================
// LIST DTOs
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class ListDto {
    private UUID id;
    private UUID boardId;
    private String name;
    private int position;
    private List<TaskDto> tasks;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateListRequest {
    @NotNull(message = "Board ID is required")
    private UUID boardId;
    @NotBlank(message = "List name cannot be blank")
    private String name;
}

// =============================================================================
// TASK DTOs
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class TaskDto {
    private UUID id;
    private UUID listId;
    private String title;
    private String description;
    private TaskPriority priority;
    private int position;
    private UUID assigneeId;
    private OffsetDateTime dueDate;
    private boolean isCompleted;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateTaskRequest {
    @NotNull(message = "List ID is required")
    private UUID listId;
    @NotBlank(message = "Task title cannot be blank")
    private String title;
    private String description;
    private TaskPriority priority = TaskPriority.MEDIUM;
    private UUID assigneeId;
    private OffsetDateTime dueDate;
}

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class UpdateTaskRequest {
    private String title;
    private String description;
    private TaskPriority priority;
    private UUID assigneeId;
    private OffsetDateTime dueDate;
    private Boolean isCompleted;
}

/** Payload for drag-and-drop reordering of a task within or across lists. */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class MoveTaskRequest {
    @NotNull(message = "Target list ID is required")
    private UUID targetListId;
    @NotNull(message = "New position is required")
    private Integer newPosition;
}

// =============================================================================
// USER DTOs
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class UserDto {
    private UUID id;
    private String email;
    private String displayName;
    private String avatarUrl;
}

// =============================================================================
// INVITE MEMBER DTO
// =============================================================================

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class InviteMemberRequest {
    @NotBlank @Email(message = "Must be a valid email address")
    private String email;
    @NotNull(message = "Role is required")
    private WorkspaceRole role;
}

// =============================================================================
// ERROR RESPONSE
// =============================================================================

@Getter @AllArgsConstructor
class ApiErrorResponse {
    private int status;
    private String error;
    private String message;
    private OffsetDateTime timestamp;
}
