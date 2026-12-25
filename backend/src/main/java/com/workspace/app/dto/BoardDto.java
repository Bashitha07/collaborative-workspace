package com.workspace.app.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Outbound view of a board inside a workspace.
 *
 * <p>The {@code lists} field is populated only when the mapper loads the
 * board's lists in order of {@code position}.
 *
 * @since 1.0.0
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BoardDto {
    /** Primary key of the board. */
    private UUID id;
    /** UUID of the parent workspace. */
    private UUID workspaceId;
    /** Board title. */
    private String name;
    /** Optional description. May be {@code null}. */
    private String description;
    /** Creation time of the board. */
    private OffsetDateTime createdAt;
    /** Ordered lists on this board. May be {@code null} when not loaded. */
    private List<ListDto> lists;
}
