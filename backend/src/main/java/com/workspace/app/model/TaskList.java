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
 * List (Kanban column) row in {@code public.lists}.
 *
 * <p>Named {@code TaskList} so it does not clash with {@link java.util.List}.
 * A list belongs to one board and holds ordered tasks. Positions are sparse
 * integers; a task move only rewrites the moved row. Entities are not
 * thread-safe; use one instance per transaction.
 *
 * @since 1.0.0
 */
@Entity
@Table(name = "lists", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaskList {

    /** Primary key of the list. */
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(columnDefinition = "uuid", updatable = false)
    private UUID id;

    /** Parent board. Loaded lazily; never null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    private Board board;

    /** Column title. Never null. */
    @Column(nullable = false)
    private String name;

    /** Sort position inside the board. Lower values come first. */
    @Column(nullable = false)
    private int position;

    /** Row creation time. Never updated. */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Time of the last list update. */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** Tasks in this list, ordered by ascending position. */
    @OneToMany(mappedBy = "list", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Builder.Default
    private List<Task> tasks = new ArrayList<>();
}
