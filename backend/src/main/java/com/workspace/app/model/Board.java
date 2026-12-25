package com.workspace.app.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Board row in {@code public.boards}.
 *
 * <p>A board belongs to one workspace and holds ordered lists. Its lists are
 * loaded lazily and sorted by ascending {@code position}; deleting a board
 * cascades to its lists and tasks. Entities are not thread-safe; use one
 * instance per transaction.
 *
 * @since 1.0.0
 */
@Entity
@Table(name = "boards", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Board {

    /** Primary key of the board. */
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    /** Parent workspace. Loaded lazily; never null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    /** Board title. Never null. */
    @Column(nullable = false)
    private String name;

    /** Optional description. May be null. */
    private String description;

    /** UUID of the user who created the board. May be null. */
    @Column(name = "created_by", columnDefinition = "uuid")
    private UUID createdBy;

    /** Row creation time. Never updated. */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Time of the last board update. */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** Lists on this board, ordered by ascending position. */
    @OneToMany(mappedBy = "board", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<TaskList> lists = new ArrayList<>();
}
