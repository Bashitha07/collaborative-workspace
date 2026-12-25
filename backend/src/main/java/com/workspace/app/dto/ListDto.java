package com.workspace.app.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

/**
 * Outbound view of a list (Kanban column) inside a board.
 *
 * <p>Lists and tasks are ordered by ascending {@code position}. Positions are
 * sparse integers, so a move only updates one row.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ListDto {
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
