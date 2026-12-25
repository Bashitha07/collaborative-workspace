package com.workspace.app.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Task (Kanban card) row in {@code public.tasks}.
 *
 * <p>A task belongs to one list and stores its priority, completion flag,
 * optional assignee and optional due date. The SQL audit trigger writes a
 * snapshot of every update and delete on this table into {@code audit_logs},
 * so no audit code is needed in the application layer. Entities are not
 * thread-safe; use one instance per transaction.
 *
 * @since 1.0.0
 */
@Entity
@Table(name = "tasks", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Task {

    /** Primary key of the task. */
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    /** Parent list. Loaded lazily; never null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "list_id", nullable = false)
    private TaskList list;

    /** Task title. Never null. */
    @Column(nullable = false)
    private String title;

    /** Raw Markdown description. Stored as TEXT; may be null. */
    @Column(columnDefinition = "TEXT")
    private String description;   // Raw Markdown

    /** Priority level. Never null; defaults to MEDIUM in the schema. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority;

    /** Sort position inside the list. Lower values come first. */
    @Column(nullable = false)
    private int position;

    /** UUID of the assigned user, or null when unassigned. */
    @Column(name = "assignee_id", columnDefinition = "uuid")
    private UUID assigneeId;

    /** UUID of the user who created the task. May be null. */
    @Column(name = "created_by", columnDefinition = "uuid")
    private UUID createdBy;

    /** Optional due time with UTC offset. May be null. */
    @Column(name = "due_date")
    private OffsetDateTime dueDate;

    /** True when the task is closed. Never null; defaults to false. */
    @Column(name = "is_completed", nullable = false)
    private boolean isCompleted;

    /** Row creation time. Never updated. */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Time of the last task update. */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
