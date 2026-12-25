package com.workspace.app.controller;

import com.workspace.app.dto.BoardDto;
import com.workspace.app.dto.CreateBoardRequest;
import com.workspace.app.service.BoardService;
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
 * BoardController — REST entry point for board operations.
 *
 * <p>Architectural responsibility: expose the board HTTP routes and translate
 * the validated caller identity into a {@link BoardService} call. The
 * controller owns no business rules and no persistence logic.
 *
 * <p>Thread safety: Spring MVC creates one controller instance. This class has
 * no mutable instance fields.
 *
 * @since 1.0.0
 */
@RestController
@RequestMapping("/api")
public class BoardController {

    private static final Logger log = LoggerFactory.getLogger(BoardController.class);

    private final BoardService boardService;

    /**
     * Constructor injection of the board service.
     *
     * @param boardService the service that holds the board rules; must not be
     *                     {@code null}.
     */
    public BoardController(BoardService boardService) {
        this.boardService = boardService;
    }

    /**
     * Lists the boards of one workspace.
     *
     * @param workspaceId UUID of the workspace from the path.
     * @param userId      UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the boards, or {@code 404} when the caller
     *         is not a member of the workspace.
     */
    @GetMapping("/workspaces/{workspaceId}/boards")
    public ResponseEntity<List<BoardDto>> getBoardsOfWorkspace(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching boards of workspace {}", userId, workspaceId);
        return ResponseEntity.ok(boardService.listForWorkspace(workspaceId, userId));
    }

    /**
     * Returns one board with its lists and tasks.
     *
     * @param boardId UUID of the board from the path.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the board, or {@code 404} when the board is
     *         missing or the caller is not a member of its workspace.
     */
    @GetMapping("/boards/{boardId}")
    public ResponseEntity<BoardDto> getBoard(
            @PathVariable UUID boardId,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching board {}", userId, boardId);
        return ResponseEntity.ok(boardService.getForUser(boardId, userId));
    }

    /**
     * Creates a board in a workspace.
     *
     * @param request JSON body with {@code workspaceId}, {@code name} and an
     *                optional {@code description}, validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 201 Created} with the new board.
     */
    @PostMapping("/boards")
    public ResponseEntity<BoardDto> createBoard(
            @Valid @RequestBody CreateBoardRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} creating board '{}'", userId, request.getName());
        BoardDto created = boardService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
