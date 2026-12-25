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

/**
 * Dtos — data transfer objects for the REST API boundary.
 *
 * <p>Architectural responsibility: this file groups the immutable-by-contract
 * request and response shapes that travel over HTTP. Entities from
 * {@code com.workspace.app.model} are never serialised directly, so database
 * columns, lazy JPA proxies and ownership fields cannot leak to clients.
 *
 * <p>Dependencies: Jakarta Bean Validation annotations ({@code @NotBlank},
 * {@code @NotNull}, {@code @Email}) validate request bodies when a handler
 * parameter is annotated with {@code @Valid}. Lombok generates getters,
 * setters, builders and no-argument constructors for JSON binding.
 *
 * <p>Thread safety: DTOs are mutable POJOs, not thread-safe. Use one instance
 * per request and do not share a DTO between threads.
 *
 * <p>Validation note: class-level constraints are enforced only when a
 * controller parameter is annotated with {@code @Valid}. DTOs marked
 * package-private cannot be referenced directly from another package, so
 * controllers in {@code controller} need public types or mapper methods to
 * use them.
 *
 * @since 1.0.0
 */

// =============================================================================
// WORKSPACE DTOs
// =============================================================================

/**
 * Outbound view of one workspace membership.
 *
 * <p>Carries the user's display name and email so the members tab can render
 * without extra calls. The role is the workspace role, not a global role.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class WorkspaceMemberDto {
    /** UUID of the member, same value as {@code auth.users.id}. */
    private UUID userId;
    /** Human-readable name from {@code public.users.display_name}. */
    private String displayName;
    /** Email from {@code public.users.email}. */
    private String email;
    /** Role of the member in this workspace: ADMIN, EDITOR or VIEWER. */
    private WorkspaceRole role;
    /** Time the user joined the workspace. */
    private OffsetDateTime joinedAt;
}

/**
 * Inbound body for {@code POST /api/workspaces}.
 *
 * <p>Only the name is required. The description is optional.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateWorkspaceRequest {
    /** Workspace name. Must not be blank. */
    @NotBlank(message = "Workspace name cannot be blank")
    private String name;
    /** Optional description. May be {@code null} or empty. */
    private String description;
}

// =============================================================================
// BOARD DTOs
// =============================================================================

/**
 * Outbound view of a board inside a workspace.
 *
 * <p>The {@code lists} field is populated only when the mapper loads the
 * board's lists in order of {@code position}.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class BoardDto {
    /** Primary key of the board. */
    private UUID id;
    /** UUID of the parent workspace. */
    private UUID workspaceId;
    /** Board title. */
    private String name;
    /** Optional description. May be {@code null}. */
    private String description;
    /** Creation time of the board. */
    private OffsetDateTime createdAt;
    /** Ordered lists on this board. May be {@code null} when not loaded. */
    private List<ListDto> lists;
}

/**
 * Inbound body for creating a board.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateBoardRequest {
    /** Parent workspace. Must not be {@code null}. */
    @NotNull(message = "Workspace ID is required")
    private UUID workspaceId;
    /** Board title. Must not be blank. */
    @NotBlank(message = "Board name cannot be blank")
    private String name;
    /** Optional description. May be {@code null}. */
    private String description;
}

// =============================================================================
// LIST DTOs
// =============================================================================

/**
 * Outbound view of a list (Kanban column) inside a board.
 *
 * <p>Lists and tasks are ordered by ascending {@code position}. Positions are
 * sparse integers, so a move only updates one row.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class ListDto {
    /** Primary key of the list. */
    private UUID id;
    /** UUID of the parent board. */
    private UUID boardId;
    /** Column title. */
    private String name;
    /** Sort position inside the board. Lower values come first. */
    private int position;
    /** Ordered tasks in this list. May be {@code null} when not loaded. */
    private List<TaskDto> tasks;
}

/**
 * Inbound body for creating a list.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateListRequest {
    /** Parent board. Must not be {@code null}. */
    @NotNull(message = "Board ID is required")
    private UUID boardId;
    /** List title. Must not be blank. */
    @NotBlank(message = "List name cannot be blank")
    private String name;
}

// =============================================================================
// TASK DTOs
// =============================================================================

/**
 * Outbound view of a task (Kanban card).
 *
 * <p>The description holds raw Markdown; the client renders it. {@code dueDate}
 * is optional and may be {@code null}. {@code assigneeId} may be {@code null}
 * for unassigned tasks.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class TaskDto {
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
    private boolean isCompleted;
    /** Creation time of the task. */
    private OffsetDateTime createdAt;
    /** Time of the last update to the task. */
    private OffsetDateTime updatedAt;
}

/**
 * Inbound body for creating a task.
 *
 * <p>Priority defaults to {@code MEDIUM} when the client omits it.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class CreateTaskRequest {
    /** Parent list. Must not be {@code null}. */
    @NotNull(message = "List ID is required")
    private UUID listId;
    /** Task title. Must not be blank. */
    @NotBlank(message = "Task title cannot be blank")
    private String title;
    /** Optional Markdown description. May be {@code null}. */
    private String description;
    /** Priority level. Defaults to {@code MEDIUM} when not sent. */
    private TaskPriority priority = TaskPriority.MEDIUM;
    /** Optional assignee UUID. May be {@code null}. */
    private UUID assigneeId;
    /** Optional due date. May be {@code null}. */
    private OffsetDateTime dueDate;
}

/**
 * Inbound body for a partial task update.
 *
 * <p>Every field is optional. A {@code null} field means "leave unchanged",
 * not "clear the value". {@code isCompleted} is a boxed {@code Boolean} so a
 * client can mark a task complete or incomplete without touching other fields.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class UpdateTaskRequest {
    /** New title, or {@code null} to keep the current one. */
    private String title;
    /** New description, or {@code null} to keep the current one. */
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

/**
 * Payload for drag-and-drop reordering of a task within or across lists.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class MoveTaskRequest {
    /** Destination list UUID. Must not be {@code null}. */
    @NotNull(message = "Target list ID is required")
    private UUID targetListId;
    /** Zero-based index in the destination list. Must not be {@code null}. */
    @NotNull(message = "New position is required")
    private Integer newPosition;
}

// =============================================================================
// USER DTOs
// =============================================================================

/**
 * Outbound view of a user profile.
 *
 * <p>Never includes secrets or auth metadata. The {@code id} matches
 * {@code auth.users.id} exactly.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class UserDto {
    /** UUID of the user. */
    private UUID id;
    /** Email address. */
    private String email;
    /** Display name shown on cards and in the members tab. */
    private String displayName;
    /** Avatar URL. May be {@code null}. */
    private String avatarUrl;
}

// =============================================================================
// INVITE MEMBER DTO
// =============================================================================

/**
 * Inbound body for inviting a user to a workspace by email.
 *
 * <p>The email must be a valid address. The role must be one of
 * {@code ADMIN}, {@code EDITOR} or {@code VIEWER}. Only an existing workspace
 * admin may call this route.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
class InviteMemberRequest {
    /** Email address of the invitee. Must be a valid email. */
    @NotBlank @Email(message = "Must be a valid email address")
    private String email;
    /** Role to grant in the workspace. Must not be {@code null}. */
    @NotNull(message = "Role is required")
    private WorkspaceRole role;
}

// =============================================================================
// ERROR RESPONSE
// =============================================================================

/**
 * Standard error body returned by REST exception handlers.
 *
 * <p>The shape matches the errors that {@code SupabaseJwtFilter} writes on
 * authentication failure, so clients can parse every error the same way.
 */
@Getter @AllArgsConstructor
class ApiErrorResponse {
    /** HTTP status code, for example 404. */
    private int status;
    /** HTTP reason phrase, for example "Not Found". */
    private String error;
    /** Human-readable message that is safe to show to the user. */
    private String message;
    /** Time the error was produced. */
    private OffsetDateTime timestamp;
}
