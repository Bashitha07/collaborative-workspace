package com.workspace.app.service;

import com.workspace.app.exception.ForbiddenException;
import com.workspace.app.exception.ResourceNotFoundException;
import com.workspace.app.model.WorkspaceMember;
import com.workspace.app.model.WorkspaceRole;
import com.workspace.app.repository.WorkspaceMemberRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * WorkspaceAccess — shared role checks for workspace content.
 *
 * <p>Architectural responsibility: give every service one place to ask "may
 * this caller read or change this workspace?". A missing membership row gives
 * {@code 404}, so the API does not reveal which IDs exist. A member whose
 * role is too low gives {@code 403}.
 *
 * <p>Role rules: {@code VIEWER} reads only; {@code EDITOR} reads and changes
 * content; {@code ADMIN} reads, changes content and deletes.
 *
 * <p>Thread safety: Spring creates one instance. The class has no mutable
 * fields and the repository is a stateless proxy.
 *
 * @since 1.0.0
 */
@Component
public class WorkspaceAccess {

    private final WorkspaceMemberRepository memberRepository;

    /**
     * Constructor injection of the membership repository.
     *
     * @param memberRepository reads {@code public.workspace_members}.
     */
    public WorkspaceAccess(WorkspaceMemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /**
     * Returns the membership row of a user in a workspace.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the caller; must not be {@code null}.
     * @return the membership row with its role.
     * @throws ResourceNotFoundException when no membership row exists.
     */
    public WorkspaceMember requireMember(UUID workspaceId, UUID userId) {
        return memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Workspace not found or you are not a member of it."));
    }

    /**
     * Checks that the caller may change content in the workspace.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the caller; must not be {@code null}.
     * @throws ResourceNotFoundException when the caller is not a member.
     * @throws ForbiddenException        when the caller is a {@code VIEWER}.
     */
    public void requireWrite(UUID workspaceId, UUID userId) {
        WorkspaceMember member = requireMember(workspaceId, userId);
        if (member.getRole() == WorkspaceRole.VIEWER) {
            throw new ForbiddenException(
                    "You need the EDITOR or ADMIN role to change content.");
        }
    }

    /**
     * Checks that the caller may delete workspace content.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the caller; must not be {@code null}.
     * @throws ResourceNotFoundException when the caller is not a member.
     * @throws ForbiddenException        when the caller is not an {@code ADMIN}.
     */
    public void requireAdmin(UUID workspaceId, UUID userId) {
        WorkspaceMember member = requireMember(workspaceId, userId);
        if (member.getRole() != WorkspaceRole.ADMIN) {
            throw new ForbiddenException("You need the ADMIN role for this action.");
        }
    }
}
