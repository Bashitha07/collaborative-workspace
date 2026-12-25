package com.workspace.app.repository;

import com.workspace.app.model.WorkspaceMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read and write access to {@code public.workspace_members}.
 *
 * <p>These methods are the source of role checks in the service layer: find
 * the membership row and read its {@code role}. The proxy is stateless and
 * safe to share between threads.
 *
 * @since 1.0.0
 */
@Repository
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    /**
     * Finds one membership row for a user in a workspace.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the user; must not be {@code null}.
     * @return the membership with its role, or {@link Optional#empty()} when
     *         the user is not a member.
     */
    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    /**
     * Checks whether a user is a member of a workspace without loading the row.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the user; must not be {@code null}.
     * @return {@code true} when a membership row exists, else {@code false}.
     */
    boolean existsByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    /**
     * Lists every member of a workspace, used by the members tab.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @return all membership rows of the workspace. Empty when there are none.
     *         The order is not defined by this query.
     */
    List<WorkspaceMember> findAllByWorkspaceId(UUID workspaceId);
}
