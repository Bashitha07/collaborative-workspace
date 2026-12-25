package com.workspace.app.controller;

import com.workspace.app.dto.CreateListRequest;
import com.workspace.app.dto.ListDto;
import com.workspace.app.service.ListService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * ListController — REST entry point for list (Kanban column) operations.
 *
 * <p>Architectural responsibility: expose the list HTTP routes and translate
 * the validated caller identity into a {@link ListService} call. The
 * controller owns no business rules and no persistence logic.
 *
 * <p>Thread safety: Spring MVC creates one controller instance. This class has
 * no mutable instance fields.
 *
 * @since 1.0.0
 */
@RestController
@RequestMapping("/api")
public class ListController {

    private static final Logger log = LoggerFactory.getLogger(ListController.class);

    private final ListService listService;

    /**
     * Constructor injection of the list service.
     *
     * @param listService the service that holds the list rules; must not be
     *                    {@code null}.
     */
    public ListController(ListService listService) {
        this.listService = listService;
    }

    /**
     * Lists the columns of one board with their tasks.
     *
     * @param boardId UUID of the board from the path.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the ordered lists and tasks, or {@code 404}
     *         when the board is missing or the caller is not a member.
     */
    @GetMapping("/boards/{boardId}/lists")
    public ResponseEntity<List<ListDto>> getListsOfBoard(
            @PathVariable UUID boardId,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching lists of board {}", userId, boardId);
        return ResponseEntity.ok(listService.listForBoard(boardId, userId));
    }

    /**
     * Creates a list at the end of a board.
     *
     * @param request JSON body with {@code boardId} and {@code name},
     *                validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 201 Created} with the new list, or {@code 403} when the
     *         caller is a {@code VIEWER}.
     */
    @PostMapping("/lists")
    public ResponseEntity<ListDto> createList(
            @Valid @RequestBody CreateListRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} creating list '{}'", userId, request.getName());
        ListDto created = listService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
