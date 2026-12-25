package com.workspace.app.repository;

import com.workspace.app.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Read and write access to {@code public.tasks}.
 *
 * <p>Spring Data JPA creates the implementation at startup. The proxy is
 * stateless and safe to share between threads.
 *
 * @since 1.0.0
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * Lists the tasks of one list in display order.
     *
     * @param listId UUID of the list; must not be {@code null}.
     * @return tasks ordered by ascending position. Empty when the list has no
     *         tasks.
     */
    List<Task> findAllByListIdOrderByPositionAsc(UUID listId);

    /**
     * Finds all incomplete tasks assigned to a specific user across all lists.
     * Used for the personal "My Tasks" dashboard view.
     *
     * @param userId UUID of the assignee; must not be {@code null}.
     * @return open tasks of that user, highest priority first, then the
     *         nearest due date; tasks without a due date come last. Empty
     *         when the user has no open tasks.
     */
    @Query("""
        SELECT t FROM Task t
        WHERE t.assigneeId = :userId
          AND t.isCompleted = false
        ORDER BY t.priority DESC, t.dueDate ASC NULLS LAST
    """)
    List<Task> findIncompleteByAssigneeId(@Param("userId") UUID userId);

    /**
     * Finds the maximum position index in a list so that a new task can be
     * appended at the bottom without a full scan.
     *
     * @param listId UUID of the list; must not be {@code null}.
     * @return the highest position value, or {@code -1} when the list is
     *         empty, so the next task can use {@code max + 1 = 0}.
     */
    @Query("SELECT COALESCE(MAX(t.position), -1) FROM Task t WHERE t.list.id = :listId")
    int findMaxPositionByListId(@Param("listId") UUID listId);
}
