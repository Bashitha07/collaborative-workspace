package com.workspace.app.dto;

import com.workspace.app.model.WorkspaceRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Outbound view of one workspace membership.
 *
 * <p>Carries the user's display name and email so the members tab can render
 * without extra calls. The role is the workspace role, not a global role.
 * The class is public because the service layer in another package builds it.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkspaceMemberDto {
    /** UUID of the member, same value as {@code auth.users.id}. */
    private UUID userId;
    /** Human-readable name from {@code public.users.display_name}. */
    private String displayName;
    /** Email from {@code public.users.email}. */
    private String email;
    /** Role of the member in this workspace: ADMIN, EDITOR or VIEWER. */
    private WorkspaceRole role;
    /** Time the user joined the workspace. */
    private OffsetDateTime joinedAt;
}
