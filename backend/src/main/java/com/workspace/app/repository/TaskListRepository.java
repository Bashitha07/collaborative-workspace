package com.workspace.app.repository;

import com.workspace.app.model.TaskList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Read and write access to {@code public.lists} (Kanban columns).
 *
 * <p>Spring Data JPA creates the implementation at startup. The proxy is
 * stateless and safe to share between threads.
 *
 * @since 1.0.0
 */
@Repository
public interface TaskListRepository extends JpaRepository<TaskList, UUID> {

    /**
     * Lists the columns of one board in display order.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @return lists ordered by ascending position. Empty when the board has
     *         no lists.
     */
    List<TaskList> findAllByBoardIdOrderByPositionAsc(UUID boardId);

    /**
     * Finds the maximum position index in a board so that new lists
     * can be appended at the end without a full scan.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @return the highest position value, or {@code -1} when the board has no
     *         lists, so the next list can use {@code max + 1 = 0}.
     */
    @Query("SELECT COALESCE(MAX(l.position), -1) FROM TaskList l WHERE l.board.id = :boardId")
    int findMaxPositionByBoardId(@Param("boardId") UUID boardId);
}
