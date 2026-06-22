package com.workspace.app.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// =============================================================================
// USER ENTITY
// Mirrors public.users — the UUID matches auth.users.id exactly.
// =============================================================================
@Entity
@Table(name = "users", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}


// =============================================================================
// WORKSPACE ENTITY
// =============================================================================
@Entity
@Table(name = "workspaces", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class Workspace {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String description;

    // owner_id FK — we store the UUID directly to avoid an extra JOIN
    // on every workspace load. Use a @ManyToOne if you need the full User.
    @Column(name = "owner_id", columnDefinition = "uuid")
    private UUID ownerId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "workspace", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<WorkspaceMember> members = new ArrayList<>();
}


// =============================================================================
// WORKSPACE_ROLE ENUM
// Must match the PostgreSQL `workspace_role` ENUM exactly (case-sensitive).
// =============================================================================
enum WorkspaceRole {
    ADMIN, EDITOR, VIEWER
}


// =============================================================================
// WORKSPACE MEMBER ENTITY
// =============================================================================
@Entity
@Table(
    name = "workspace_members",
    schema = "public",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_workspace_member",
        columnNames = {"workspace_id", "user_id"}
    )
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class WorkspaceMember {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkspaceRole role;

    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;
}


// =============================================================================
// BOARD ENTITY
// =============================================================================
@Entity
@Table(name = "boards", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class Board {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "created_by", columnDefinition = "uuid")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "board", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<TaskList> lists = new ArrayList<>();
}


// =============================================================================
// LIST (TASK COLUMN) ENTITY
// Named TaskList to avoid collision with java.util.List
// =============================================================================
@Entity
@Table(name = "lists", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class TaskList {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    private Board board;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int position;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "list", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<Task> tasks = new ArrayList<>();
}


// =============================================================================
// TASK_PRIORITY ENUM
// =============================================================================
enum TaskPriority {
    LOW, MEDIUM, HIGH, CRITICAL
}


// =============================================================================
// TASK ENTITY
// =============================================================================
@Entity
@Table(name = "tasks", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "list_id", nullable = false)
    private TaskList list;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;   // Raw Markdown

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority;

    @Column(nullable = false)
    private int position;

    @Column(name = "assignee_id", columnDefinition = "uuid")
    private UUID assigneeId;

    @Column(name = "created_by", columnDefinition = "uuid")
    private UUID createdBy;

    @Column(name = "due_date")
    private OffsetDateTime dueDate;

    @Column(name = "is_completed", nullable = false)
    private boolean isCompleted;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
