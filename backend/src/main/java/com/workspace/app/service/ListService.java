package com.workspace.app.service;

import com.workspace.app.dto.CreateListRequest;
import com.workspace.app.dto.ListDto;
import com.workspace.app.exception.ResourceNotFoundException;
import com.workspace.app.model.Board;
import com.workspace.app.model.TaskList;
import com.workspace.app.repository.BoardRepository;
import com.workspace.app.repository.TaskListRepository;
import com.workspace.app.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * ListService — business rules for Kanban lists (columns).
 *
 * <p>Architectural responsibility: own the rules for lists that sit between
 * the HTTP controller and the repositories. It checks membership through
 * {@link WorkspaceAccess}, trims and validates the name and picks the next
 * free position at the end of the board.
 *
 * <p>Thread safety: Spring creates one service instance. The class has no
 * mutable fields and all repositories are stateless proxies.
 *
 * @since 1.0.0
 */
@Service
public class ListService {

    private static final Logger log = LoggerFactory.getLogger(ListService.class);

    /** Maximum list name length accepted from a client. */
    private static final int MAX_NAME_LENGTH = 120;

    private final TaskListRepository listRepository;
    private final TaskRepository taskRepository;
    private final BoardRepository boardRepository;
    private final WorkspaceAccess access;
    private final ApiMapper mapper;

    /**
     * Constructor injection of the dependencies used by this service.
     *
     * @param listRepository  reads and writes {@code public.lists}.
     * @param taskRepository  reads tasks to fill each list.
     * @param boardRepository reads the parent board of a new list.
     * @param access          membership and role checks.
     * @param mapper          entity-to-DTO mapping.
     */
    public ListService(
            TaskListRepository listRepository,
            TaskRepository taskRepository,
            BoardRepository boardRepository,
            WorkspaceAccess access,
            ApiMapper mapper
    ) {
        this.listRepository = listRepository;
        this.taskRepository = taskRepository;
        this.boardRepository = boardRepository;
        this.access = access;
        this.mapper = mapper;
    }

    /**
     * Lists the columns of a board with their tasks, in display order.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @param userId  UUID of the authenticated caller.
     * @return the lists of the board with ordered tasks.
     * @throws ResourceNotFoundException when the board is missing or the
     *                                   caller is not a member of its workspace.
     */
    @Transactional(readOnly = true)
    public List<ListDto> listForBoard(UUID boardId, UUID userId) {
        Board board = requireBoard(boardId);
        access.requireMember(board.getWorkspace().getId(), userId);
        return listDtosForBoard(boardId);
    }

    /**
     * Creates a list at the end of a board.
     *
     * @param userId  UUID of the authenticated caller; must be an
     *                {@code EDITOR} or {@code ADMIN} of the workspace.
     * @param request validated request body.
     * @return the new list with an empty task list.
     * @throws ResourceNotFoundException when the board is missing or the
     *                                   caller is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is a {@code VIEWER}.
     * @throws IllegalArgumentException  when the trimmed name is blank or too long.
     */
    @Transactional
    public ListDto create(UUID userId, CreateListRequest request) {
        Board board = requireBoard(request.getBoardId());
        access.requireWrite(board.getWorkspace().getId(), userId);

        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("List name cannot be blank.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "List name cannot exceed " + MAX_NAME_LENGTH + " characters.");
        }

        int position = listRepository.findMaxPositionByBoardId(board.getId()) + 1;

        TaskList list = TaskList.builder()
                .board(board)
                .name(name)
                .position(position)
                .build();
        TaskList saved = listRepository.save(list);

        log.info("User {} created list {} in board {}", userId, saved.getId(), board.getId());
        return mapper.toListDto(saved, List.of());
    }

    /**
     * Loads the lists of a board with their tasks, without access checks.
     *
     * <p>Package-private helper for {@link BoardService}, which has already
     * checked membership for the same caller.
     *
     * @param boardId UUID of the board; must not be {@code null}.
     * @return the lists of the board with ordered tasks.
     */
    @Transactional(readOnly = true)
    List<ListDto> listDtosForBoard(UUID boardId) {
        return listRepository.findAllByBoardIdOrderByPositionAsc(boardId).stream()
                .map(list -> mapper.toListDto(list,
                        taskRepository.findAllByListIdOrderByPositionAsc(list.getId()).stream()
                                .map(mapper::toTaskDto)
                                .toList()))
                .toList();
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
