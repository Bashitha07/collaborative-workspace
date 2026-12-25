package com.workspace.app.service;

import com.workspace.app.dto.BoardDto;
import com.workspace.app.dto.CreateBoardRequest;
import com.workspace.app.exception.ResourceNotFoundException;
import com.workspace.app.model.Board;
import com.workspace.app.model.Workspace;
import com.workspace.app.repository.BoardRepository;
import com.workspace.app.repository.WorkspaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * BoardService — business rules for boards inside a workspace.
 *
 * <p>Architectural responsibility: own the rules for boards that sit between
 * the HTTP controller and the repositories. It checks membership through
 * {@link WorkspaceAccess}, trims and validates the name and description, and
 * maps entities to DTOs through {@link ApiMapper}.
 *
 * <p>Thread safety: Spring creates one service instance. The class has no
 * mutable fields and all repositories are stateless proxies.
 *
 * @since 1.0.0
 */
@Service
public class BoardService {

    private static final Logger log = LoggerFactory.getLogger(BoardService.class);

    /** Maximum board name length accepted from a client. */
    private static final int MAX_NAME_LENGTH = 120;

    /** Maximum board description length accepted from a client. */
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private final BoardRepository boardRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ListService listService;
    private final WorkspaceAccess access;
    private final ApiMapper mapper;

    /**
     * Constructor injection of the dependencies used by this service.
     *
     * @param boardRepository     reads and writes {@code public.boards}.
     * @param workspaceRepository loads the parent workspace of a new board.
     * @param listService         loads the lists and tasks of a board.
     * @param access              membership and role checks.
     * @param mapper              entity-to-DTO mapping.
     */
    public BoardService(
            BoardRepository boardRepository,
            WorkspaceRepository workspaceRepository,
            ListService listService,
            WorkspaceAccess access,
            ApiMapper mapper
    ) {
        this.boardRepository = boardRepository;
        this.workspaceRepository = workspaceRepository;
        this.listService = listService;
        this.access = access;
        this.mapper = mapper;
    }

    /**
     * Lists the boards of a workspace, oldest first, without lists.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @param userId      UUID of the authenticated caller.
     * @return the boards of the workspace; {@code lists} is {@code null}.
     * @throws ResourceNotFoundException when the caller is not a member.
     */
    @Transactional(readOnly = true)
    public List<BoardDto> listForWorkspace(UUID workspaceId, UUID userId) {
        access.requireMember(workspaceId, userId);
        return boardRepository.findAllByWorkspaceIdOrderByCreatedAtAsc(workspaceId).stream()
                .map(board -> mapper.toBoardDto(board, null))
                .toList();
    }

    /**
     * Returns one board with its ordered lists and their tasks.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @param userId  UUID of the authenticated caller.
     * @return the board with lists and tasks.
     * @throws ResourceNotFoundException when the board is missing or the
     *                                   caller is not a member of its workspace.
     */
    @Transactional(readOnly = true)
    public BoardDto getForUser(UUID boardId, UUID userId) {
        Board board = requireBoard(boardId);
        access.requireMember(board.getWorkspace().getId(), userId);
        return mapper.toBoardDto(board, listService.listDtosForBoard(boardId));
    }

    /**
     * Creates a board in a workspace.
     *
     * @param userId  UUID of the authenticated caller; must be an
     *                {@code EDITOR} or {@code ADMIN} of the workspace.
     * @param request validated request body.
     * @return the new board with an empty list of lists.
     * @throws ResourceNotFoundException when the caller is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is a {@code VIEWER}.
     * @throws IllegalArgumentException  when the trimmed name is blank or the
     *                                   name or description is too long.
     */
    @Transactional
    public BoardDto create(UUID userId, CreateBoardRequest request) {
        access.requireWrite(request.getWorkspaceId(), userId);

        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Board name cannot be blank.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Board name cannot exceed " + MAX_NAME_LENGTH + " characters.");
        }

        String description = request.getDescription() == null ? null : request.getDescription().trim();
        if (description != null && description.isEmpty()) {
            description = null;
        }
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Board description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
        }

        Workspace workspace = workspaceRepository.getReferenceById(request.getWorkspaceId());
        Board board = Board.builder()
                .workspace(workspace)
                .name(name)
                .description(description)
                .createdBy(userId)
                .build();
        Board saved = boardRepository.save(board);

        log.info("User {} created board {} in workspace {}",
                userId, saved.getId(), request.getWorkspaceId());
        return mapper.toBoardDto(saved, List.of());
    }

    /**
     * Finds a board or raises a {@code 404} error.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @return the board entity.
     * @throws ResourceNotFoundException when no board has this ID.
     */
    private Board requireBoard(UUID boardId) {
        if (boardId == null) {
            throw new ResourceNotFoundException("Board not found.");
        }
        return boardRepository.findById(boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Board not found."));
    }
}
