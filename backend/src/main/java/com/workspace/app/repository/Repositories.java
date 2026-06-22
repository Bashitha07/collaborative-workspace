package com.workspace.app.repository;

import com.workspace.app.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// =============================================================================
// USER REPOSITORY
// =============================================================================
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
}


// =============================================================================
// WORKSPACE REPOSITORY
// =============================================================================
@Repository
interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    /**
     * Returns all workspaces where the given user is a member (any role).
     * The JOIN through workspace_members is explicit to leverage the
     * idx_workspace_members_user_id index.
     */
    @Query("""
        SELECT w FROM Workspace w
        JOIN WorkspaceMember m ON m.workspace.id = w.id
        WHERE m.userId = :userId
        ORDER BY w.createdAt DESC
    """)
    List<Workspace> findAllByMemberUserId(@Param("userId") UUID userId);
}


// =============================================================================
// WORKSPACE MEMBER REPOSITORY
// =============================================================================
@Repository
interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    boolean existsByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    List<WorkspaceMember> findAllByWorkspaceId(UUID workspaceId);
}


// =============================================================================
// BOARD REPOSITORY
// =============================================================================
@Repository
interface BoardRepository extends JpaRepository<Board, UUID> {

    List<Board> findAllByWorkspaceIdOrderByCreatedAtAsc(UUID workspaceId);
}


// =============================================================================
// LIST (TASKLIST) REPOSITORY
// =============================================================================
@Repository
interface TaskListRepository extends JpaRepository<TaskList, UUID> {

    List<TaskList> findAllByBoardIdOrderByPositionAsc(UUID boardId);

    /**
     * Finds the maximum position index in a board so that new lists
     * can be appended at the end without a full scan.
     */
    @Query("SELECT COALESCE(MAX(l.position), -1) FROM TaskList l WHERE l.board.id = :boardId")
    int findMaxPositionByBoardId(@Param("boardId") UUID boardId);
}


// =============================================================================
// TASK REPOSITORY
// =============================================================================
@Repository
interface TaskRepository extends JpaRepository<Task, UUID> {

    List<Task> findAllByListIdOrderByPositionAsc(UUID listId);

    /**
     * Finds all incomplete tasks assigned to a specific user across all lists.
     * Used for the personal "My Tasks" dashboard view.
     */
    @Query("""
        SELECT t FROM Task t
        WHERE t.assigneeId = :userId
          AND t.isCompleted = false
        ORDER BY t.priority DESC, t.dueDate ASC NULLS LAST
    """)
    List<Task> findIncompleteByAssigneeId(@Param("userId") UUID userId);

    @Query("SELECT COALESCE(MAX(t.position), -1) FROM Task t WHERE t.list.id = :listId")
    int findMaxPositionByListId(@Param("listId") UUID listId);
}
