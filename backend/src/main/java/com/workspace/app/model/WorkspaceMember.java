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
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Membership row in {@code public.workspace_members}.
 *
 * <p>Joins one user to one workspace with a role. The unique constraint
 * {@code uq_workspace_member} on {@code (workspace_id, user_id)} prevents
 * duplicate membership. The RLS policies read this table on every query, so
 * a missing row means the user cannot see or change the workspace.
 *
 * <p>Entities are not thread-safe; use one instance per transaction.
 *
 * @since 1.0.0
 */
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
public class WorkspaceMember {

    /** Primary key of the membership row. */
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    /** Parent workspace. Loaded lazily; never null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    /** UUID of the member user. Stored as a raw UUID; never null. */
    @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
    private UUID userId;

    /** Role of the user in this workspace. Never null. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkspaceRole role;

    /** Time the user joined the workspace. Never updated. */
    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;
}
