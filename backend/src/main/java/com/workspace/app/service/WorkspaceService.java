package com.workspace.app.service;

import com.workspace.app.dto.CreateWorkspaceRequest;
import com.workspace.app.dto.UpdateWorkspaceRequest;
import com.workspace.app.dto.WorkspaceDto;
import com.workspace.app.dto.WorkspaceMemberDto;
import com.workspace.app.exception.WorkspaceNotFoundException;
import com.workspace.app.model.User;
import com.workspace.app.model.Workspace;
import com.workspace.app.model.WorkspaceMember;
import com.workspace.app.model.WorkspaceRole;
import com.workspace.app.repository.UserRepository;
import com.workspace.app.repository.WorkspaceMemberRepository;
import com.workspace.app.repository.WorkspaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * WorkspaceService — business rules for workspaces.
 *
 * <p>Architectural responsibility: own the rules that sit between the HTTP
 * controller and the repositories. The controller only passes the caller's
 * UUID and the request body; this class checks membership, validates input
 * that Bean Validation cannot see (trimmed, non-blank, size), maps entities to
 * DTOs and controls transaction boundaries.
 *
 * <p>Access control: a caller can read a workspace only when a membership row
 * exists for that caller and workspace. The database RLS policies enforce the
 * same rule, so the service check is a second, independent guard.
 *
 * <p>Thread safety: Spring creates one service instance. The class has no
 * mutable fields and all repositories are stateless proxies, so concurrent
 * requests cannot share state.
 *
 * @since 1.0.0
 */
@Service
public class WorkspaceService {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceService.class);

    /** Maximum workspace name length accepted from a client. */
    private static final int MAX_NAME_LENGTH = 120;

    /** Maximum workspace description length accepted from a client. */
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WorkspaceAccess access;

    /**
     * Constructor injection of the dependencies used by this service.
     *
     * @param workspaceRepository reads and writes {@code public.workspaces}.
     * @param memberRepository    reads and writes {@code public.workspace_members}.
     * @param userRepository      reads profile rows to fill member names and emails.
     * @param access              membership and role checks.
     */
    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            WorkspaceMemberRepository memberRepository,
            UserRepository userRepository,
            WorkspaceAccess access
    ) {
        this.workspaceRepository = workspaceRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.access = access;
    }

    /**
     * Lists every workspace the caller belongs to, newest first.
     *
     * <p>Members are not loaded in the list view, so {@code members} is
     * {@code null} in each returned DTO. The list view only needs the name,
     * description and creation time.
     *
     * @param userId UUID of the authenticated caller; must not be {@code null}.
     * @return the caller's workspaces. Empty when the user has no membership.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceDto> listForUser(UUID userId) {
        log.debug("Listing workspaces for user {}", userId);
        return workspaceRepository.findAllByMemberUserId(userId).stream()
                .map(workspace -> toDto(workspace, null))
                .toList();
    }

    /**
     * Returns one workspace with its members when the caller is a member.
     *
     * <p>A missing workspace and a workspace the caller cannot see give the
     * same {@link WorkspaceNotFoundException}, so the API does not reveal
     * which IDs exist.
     *
     * @param workspaceId UUID of the requested workspace; must not be {@code null}.
     * @param userId      UUID of the authenticated caller; must not be {@code null}.
     * @return the workspace with its member list ordered as stored.
     * @throws WorkspaceNotFoundException when the workspace does not exist or
     *                                    the caller is not a member.
     */
    @Transactional(readOnly = true)
    public WorkspaceDto getForUser(UUID workspaceId, UUID userId) {
        log.debug("Loading workspace {} for user {}", workspaceId, userId);
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .filter(found -> memberRepository.existsByWorkspaceIdAndUserId(workspaceId, userId))
                .orElseThrow(() -> new WorkspaceNotFoundException(
                        "Workspace not found or you are not a member of it."));
        return toDto(workspace, memberRepository.findAllByWorkspaceId(workspaceId));
    }

    /**
     * Creates a workspace and makes the caller its owner and first admin.
     *
     * <p>The workspace row and the {@code ADMIN} membership row are saved in
     * one transaction, so a workspace is never left without an admin. The
     * name is trimmed before validation and before save.
     *
     * @param userId  UUID of the authenticated caller, who becomes owner and
     *                first {@code ADMIN}; must not be {@code null}.
     * @param request validated request body; must not be {@code null}.
     * @return the new workspace with the admin membership in {@code members}.
     * @throws IllegalArgumentException when the trimmed name is blank or the
     *                                  name or description is too long.
     */
    @Transactional
    public WorkspaceDto create(UUID userId, CreateWorkspaceRequest request) {
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Workspace name cannot be blank.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Workspace name cannot exceed " + MAX_NAME_LENGTH + " characters.");
        }

        String description = request.getDescription() == null ? null : request.getDescription().trim();
        if (description != null && description.isEmpty()) {
            description = null;
        }
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Workspace description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
        }

        Workspace workspace = Workspace.builder()
                .name(name)
                .description(description)
                .ownerId(userId)
                .build();
        Workspace saved = workspaceRepository.save(workspace);

        WorkspaceMember membership = WorkspaceMember.builder()
                .workspace(saved)
                .userId(userId)
                .role(WorkspaceRole.ADMIN)
                .build();
        WorkspaceMember savedMembership = memberRepository.save(membership);

        log.info("User {} created workspace {}", userId, saved.getId());
        return toDto(saved, List.of(savedMembership));
    }

    /**
     * Updates the name or the description of a workspace.
     *
     * <p>A {@code null} field keeps the current value. An empty description
     * clears the description. The caller must be an {@code EDITOR} or
     * {@code ADMIN} of the workspace.
     *
     * @param userId      UUID of the authenticated caller; must not be {@code null}.
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param request     partial update body; must not be {@code null}.
     * @return the updated workspace with its members.
     * @throws WorkspaceNotFoundException when the workspace is missing or the
     *                                    caller is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                    is a {@code VIEWER}.
     * @throws IllegalArgumentException   when a field value is not valid.
     */
    @Transactional
    public WorkspaceDto update(UUID userId, UUID workspaceId, UpdateWorkspaceRequest request) {
        access.requireWrite(workspaceId, userId);
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new WorkspaceNotFoundException("Workspace not found."));

        if (request.getName() != null) {
            String name = request.getName().trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Workspace name cannot be blank.");
            }
            if (name.length() > MAX_NAME_LENGTH) {
                throw new IllegalArgumentException(
                        "Workspace name cannot exceed " + MAX_NAME_LENGTH + " characters.");
            }
            workspace.setName(name);
        }
        if (request.getDescription() != null) {
            String description = request.getDescription().trim();
            if (description.length() > MAX_DESCRIPTION_LENGTH) {
                throw new IllegalArgumentException(
                        "Workspace description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
            }
            workspace.setDescription(description.isEmpty() ? null : description);
        }

        Workspace saved = workspaceRepository.save(workspace);
        log.info("User {} updated workspace {}", userId, workspaceId);
        return toDto(saved, memberRepository.findAllByWorkspaceId(workspaceId));
    }

    /**
     * Deletes a workspace and all its content. Only workspace admins may
     * delete. The database cascades the delete to members, boards, lists and
     * tasks.
     *
     * @param userId      UUID of the authenticated caller; must not be {@code null}.
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @throws WorkspaceNotFoundException when the workspace is missing or the
     *                                    caller is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                    is not an {@code ADMIN}.
     */
    @Transactional
    public void delete(UUID userId, UUID workspaceId) {
        access.requireAdmin(workspaceId, userId);
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new WorkspaceNotFoundException("Workspace not found."));
        workspaceRepository.delete(workspace);
        log.info("User {} deleted workspace {}", userId, workspaceId);
    }

    /**
     * Maps an entity to its outbound DTO.
     *
     * @param workspace the persisted workspace entity.
     * @param members   loaded membership rows, or {@code null} when the caller
     *                  does not need the member list.
     * @return the DTO with members mapped when {@code members} is not null.
     */
    private WorkspaceDto toDto(Workspace workspace, List<WorkspaceMember> members) {
        return WorkspaceDto.builder()
                .id(workspace.getId())
                .name(workspace.getName())
                .description(workspace.getDescription())
                .ownerId(workspace.getOwnerId())
                .createdAt(workspace.getCreatedAt())
                .members(members == null ? null : toMemberDtos(members))
                .build();
    }

    /**
     * Maps membership rows to DTOs, loading all profile rows in one query.
     *
     * <p>A member without a profile row still appears in the list, with
     * {@code null} display name and email, so a broken trigger does not hide
     * membership data.
     *
     * @param members membership rows to map; must not be {@code null}.
     * @return one DTO per membership row, in the same order.
     */
    private List<WorkspaceMemberDto> toMemberDtos(List<WorkspaceMember> members) {
        Set<UUID> userIds = members.stream()
                .map(WorkspaceMember::getUserId)
                .collect(Collectors.toSet());

        Map<UUID, User> usersById = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return members.stream()
                .map(member -> {
                    User user = usersById.get(member.getUserId());
                    return WorkspaceMemberDto.builder()
                            .userId(member.getUserId())
                            .displayName(user != null ? user.getDisplayName() : null)
                            .email(user != null ? user.getEmail() : null)
                            .role(member.getRole())
                            .joinedAt(member.getJoinedAt())
                            .build();
                })
                .toList();
    }
}
