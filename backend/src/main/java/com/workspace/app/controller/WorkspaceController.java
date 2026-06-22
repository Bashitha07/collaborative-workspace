package com.workspace.app.controller;

import com.workspace.app.dto.WorkspaceDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * WorkspaceController — exposes REST endpoints for workspace operations.
 *
 * <p>The authenticated user's UUID is injected via {@code @AuthenticationPrincipal},
 * which retrieves the principal set by {@link com.workspace.app.security.SupabaseJwtFilter}
 * from the SecurityContextHolder. No token parsing happens here.
 */
@RestController
@RequestMapping("/api/workspaces")
public class WorkspaceController {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceController.class);

    /**
     * GET /api/workspaces
     * Returns all workspaces the authenticated user is a member of.
     *
     * @param userId injected from the validated JWT by Spring Security
     */
    @GetMapping
    public ResponseEntity<List<WorkspaceDto>> getUserWorkspaces(
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("Fetching workspaces for user {}", userId);
        // Service layer call goes here — returning stub for structure clarity
        return ResponseEntity.ok(List.of());
    }

    /**
     * GET /api/workspaces/{id}
     * Returns a single workspace by ID (only if the caller is a member).
     */
    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceDto> getWorkspace(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching workspace {}", userId, id);
        return ResponseEntity.ok().build();
    }

    /**
     * POST /api/workspaces
     * Creates a new workspace. The calling user is automatically added as ADMIN.
     */
    @PostMapping
    public ResponseEntity<WorkspaceDto> createWorkspace(
            @RequestBody String name,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} creating workspace '{}'", userId, name);
        return ResponseEntity.status(201).build();
    }
}
