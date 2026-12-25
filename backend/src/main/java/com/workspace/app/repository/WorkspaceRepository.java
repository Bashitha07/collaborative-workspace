package com.workspace.app.repository;

import com.workspace.app.model.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Read and write access to {@code public.workspaces}.
 *
 * <p>Spring Data JPA creates the implementation at startup. The proxy is
 * stateless and safe to share between threads; rows returned are filtered by
 * the database RLS policies for the current caller.
 *
 * @since 1.0.0
 */
@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    /**
     * Returns all workspaces where the given user is a member (any role).
     * The JOIN through workspace_members is explicit to leverage the
     * idx_workspace_members_user_id index.
     *
     * @param userId UUID of the user; must not be {@code null}.
     * @return workspaces the user belongs to, newest first. Empty when the
     *         user has no membership.
     */
    @Query("""
        SELECT w FROM Workspace w
        JOIN WorkspaceMember m ON m.workspace.id = w.id
        WHERE m.userId = :userId
        ORDER BY w.createdAt DESC
    """)
    List<Workspace> findAllByMemberUserId(@Param("userId") UUID userId);
}
