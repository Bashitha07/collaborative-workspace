package com.workspace.app.dto;

import com.workspace.app.model.WorkspaceRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Outbound view of a workspace.
 *
 * <p>Contains the workspace fields plus the membership list. The membership
 * list is {@code null} when the mapper does not load members. The class is
 * public because controllers in another package return it from their
 * handlers.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkspaceDto {
    /** Primary key of the workspace. */
    private UUID id;
    /** Display name shown in the workspace picker. */
    private String name;
    /** Optional free-text description. May be {@code null}. */
    private String description;
    /** UUID of the user who created the workspace. */
    private UUID ownerId;
    /** Creation time in UTC offset form. */
    private OffsetDateTime createdAt;
    /** Members of this workspace. May be {@code null} when not loaded. */
    private List<WorkspaceMemberDto> members;
}
