package com.workspace.app.controller;

import com.workspace.app.dto.CreateWorkspaceRequest;
import com.workspace.app.dto.UpdateWorkspaceRequest;
import com.workspace.app.dto.WorkspaceDto;
import com.workspace.app.service.WorkspaceService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * WorkspaceController — REST entry point for workspace operations.
 *
 * <p>Architectural responsibility: expose the {@code /api/workspaces} HTTP
 * routes and translate the validated caller identity into a service call.
 * The controller owns no business rules and no persistence logic.
 * {@link WorkspaceService} holds the rules, and {@code GlobalExceptionHandler}
 * turns its exceptions into JSON error responses. Row-level access control is
 * enforced in three places: these routes require an authenticated caller (see
 * {@code SecurityConfig}), the service layer checks membership, and
 * PostgreSQL Row-Level Security policies filter the rows that the API can
 * read or change.
 *
 * <p>Dependencies: the authenticated user's UUID arrives through
 * {@code @AuthenticationPrincipal}. Spring fills it from the
 * {@code SecurityContextHolder} entry created by
 * {@link com.workspace.app.security.SupabaseJwtFilter}. No token parsing
 * happens in this class.
 *
 * <p>Thread safety: Spring MVC creates one controller instance and serves
 * requests on many threads. This class has no mutable instance fields
 * (the logger is thread-safe and {@code static final}), so concurrent
 * requests cannot share state.
 *
 * @since 1.0.0
 */
@RestController
@RequestMapping("/api/workspaces")
public class WorkspaceController {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceController.class);

    private final WorkspaceService workspaceService;

    /**
     * Constructor injection of the workspace service.
     *
     * @param workspaceService the service that holds the workspace rules;
     *                         must not be {@code null}.
     */
    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    /**
     * Lists every workspace the authenticated user belongs to.
     *
     * <p>Business intent: powers the workspace picker on the dashboard.
     * Visibility rule: a caller sees a workspace only when a row exists in
     * {@code workspace_members} for that caller and workspace, which the
     * database RLS policy also enforces.
     *
     * @param userId UUID of the authenticated caller, taken from the
     *               {@code sub} claim of the validated JWT. Injected by
     *               Spring Security; never {@code null} on a protected route.
     * @return {@code 200 OK} with the caller's workspaces, or an empty list
     *         when the user has no membership yet.
     */
    @GetMapping
    public ResponseEntity<List<WorkspaceDto>> getUserWorkspaces(
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("Fetching workspaces for user {}", userId);
        return ResponseEntity.ok(workspaceService.listForUser(userId));
    }

    /**
     * Returns one workspace by its identifier.
     *
     * <p>Business intent: loads workspace details and its members for the
     * settings screen. The caller must be a member of the workspace; a
     * non-member gets {@code 404 Not Found}, the same answer as a missing
     * workspace, so the API does not reveal which IDs exist.
     *
     * @param id     UUID of the requested workspace, taken from the path
     *               segment {@code /{id}}. Must be a valid UUID or Spring
     *               returns {@code 400 Bad Request}.
     * @param userId UUID of the authenticated caller from the validated JWT.
     * @return {@code 200 OK} with the workspace, or {@code 404 Not Found} when
     *         it does not exist or the caller is not a member.
     */
    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceDto> getWorkspace(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching workspace {}", userId, id);
        return ResponseEntity.ok(workspaceService.getForUser(id, userId));
    }

    /**
     * Creates a new workspace and makes the caller its owner and first admin.
     *
     * <p>Business intent: starts a new team space. The write is atomic: the
     * workspace row and the {@code ADMIN} membership row are created in one
     * transaction so a workspace is never left without an admin. Bean
     * Validation rejects a blank or long name with {@code 400 Bad Request}
     * before the service runs.
     *
     * @param request JSON body with {@code name} (required) and
     *                {@code description} (optional), validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller, who becomes the owner
     *                and the first {@code ADMIN} member.
     * @return {@code 201 Created} with the new workspace in the body.
     */
    @PostMapping
    public ResponseEntity<WorkspaceDto> createWorkspace(
            @Valid @RequestBody CreateWorkspaceRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} creating workspace '{}'", userId, request.getName());
        WorkspaceDto created = workspaceService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Updates the name or the description of a workspace.
     *
     * <p>A field that is not sent stays unchanged. An empty description
     * clears the description. The caller must be an {@code EDITOR} or
     * {@code ADMIN} of the workspace; a {@code VIEWER} gets {@code 403}.
     *
     * @param id      UUID of the workspace from the path.
     * @param request partial update body, validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the updated workspace, or {@code 404} when
     *         the workspace is missing or the caller is not a member.
     */
    @PatchMapping("/{id}")
    public ResponseEntity<WorkspaceDto> updateWorkspace(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateWorkspaceRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} updating workspace {}", userId, id);
        return ResponseEntity.ok(workspaceService.update(userId, id, request));
    }

    /**
     * Deletes a workspace and all its content. Only an {@code ADMIN} may
     * delete.
     *
     * @param id     UUID of the workspace from the path.
     * @param userId UUID of the authenticated caller from the JWT.
     * @return {@code 204 No Content} on success, {@code 403} for a lower role,
     *         or {@code 404} when the workspace is missing or the caller is
     *         not a member.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteWorkspace(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} deleting workspace {}", userId, id);
        workspaceService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
