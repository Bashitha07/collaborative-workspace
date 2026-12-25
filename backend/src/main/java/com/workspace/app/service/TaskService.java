package com.workspace.app.service;

import com.workspace.app.dto.CreateTaskRequest;
import com.workspace.app.dto.MoveTaskRequest;
import com.workspace.app.dto.TaskDto;
import com.workspace.app.dto.UpdateTaskRequest;
import com.workspace.app.exception.ResourceNotFoundException;
import com.workspace.app.model.Task;
import com.workspace.app.model.TaskList;
import com.workspace.app.model.TaskPriority;
import com.workspace.app.repository.TaskListRepository;
import com.workspace.app.repository.TaskRepository;
import com.workspace.app.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * TaskService — business rules for tasks (Kanban cards).
 *
 * <p>Architectural responsibility: own the rules for tasks that sit between
 * the HTTP controller and the repositories. It checks membership and role
 * through {@link WorkspaceAccess}, validates text fields, keeps the task
 * positions dense on a move and maps entities to DTOs.
 *
 * <p>Position rule: the database has a unique constraint on
 * {@code (list_id, position)}. A move renumbers the affected lists. Phase 1
 * writes temporary negative positions and flushes; phase 2 writes the final
 * {@code 0..n-1} positions and flushes. The constraint therefore holds after
 * each statement.
 *
 * <p>Thread safety: Spring creates one service instance. The class has no
 * mutable fields and all repositories are stateless proxies.
 *
 * @since 1.0.0
 */
@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    /** Maximum task title length accepted from a client. */
    private static final int MAX_TITLE_LENGTH = 200;

    /** Maximum task description length accepted from a client. */
    private static final int MAX_DESCRIPTION_LENGTH = 5000;

    private final TaskRepository taskRepository;
    private final TaskListRepository listRepository;
    private final UserRepository userRepository;
    private final WorkspaceAccess access;
    private final ApiMapper mapper;

    /**
     * Constructor injection of the dependencies used by this service.
     *
     * @param taskRepository reads and writes {@code public.tasks}.
     * @param listRepository loads the parent list and the target list.
     * @param userRepository checks that an assignee exists.
     * @param access         membership and role checks.
     * @param mapper         entity-to-DTO mapping.
     */
    public TaskService(
            TaskRepository taskRepository,
            TaskListRepository listRepository,
            UserRepository userRepository,
            WorkspaceAccess access,
            ApiMapper mapper
    ) {
        this.taskRepository = taskRepository;
        this.listRepository = listRepository;
        this.userRepository = userRepository;
        this.access = access;
        this.mapper = mapper;
    }

    /**
     * Lists the tasks of a list in display order.
     *
     * @param listId UUID of the list; must not be {@code null}.
     * @param userId UUID of the authenticated caller.
     * @return the tasks of the list, ordered by ascending position.
     * @throws ResourceNotFoundException when the list is missing or the caller
     *                                   is not a member of its workspace.
     */
    @Transactional(readOnly = true)
    public List<TaskDto> listForList(UUID listId, UUID userId) {
        TaskList list = requireList(listId, "List not found.");
        access.requireMember(list.getBoard().getWorkspace().getId(), userId);
        return taskRepository.findAllByListIdOrderByPositionAsc(listId).stream()
                .map(mapper::toTaskDto)
                .toList();
    }

    /**
     * Creates a task at the end of a list.
     *
     * @param userId  UUID of the authenticated caller; must be an
     *                {@code EDITOR} or {@code ADMIN} of the workspace.
     * @param request validated request body.
     * @return the new task.
     * @throws ResourceNotFoundException when the list is missing or the caller
     *                                   is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is a {@code VIEWER}.
     * @throws IllegalArgumentException  when the title is blank or too long,
     *                                   the description is too long, or the
     *                                   assignee does not exist.
     */
    @Transactional
    public TaskDto create(UUID userId, CreateTaskRequest request) {
        TaskList list = requireList(request.getListId(), "List not found.");
        access.requireWrite(list.getBoard().getWorkspace().getId(), userId);

        String title = request.getTitle() == null ? "" : request.getTitle().trim();
        if (title.isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be blank.");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException(
                    "Task title cannot exceed " + MAX_TITLE_LENGTH + " characters.");
        }

        String description = normalizeDescription(request.getDescription());
        UUID assigneeId = resolveAssignee(request.getAssigneeId());

        int position = taskRepository.findMaxPositionByListId(list.getId()) + 1;

        Task task = Task.builder()
                .list(list)
                .title(title)
                .description(description)
                .priority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority())
                .position(position)
                .assigneeId(assigneeId)
                .createdBy(userId)
                .dueDate(request.getDueDate())
                .isCompleted(false)
                .build();
        Task saved = taskRepository.save(task);

        log.info("User {} created task {} in list {}", userId, saved.getId(), list.getId());
        return mapper.toTaskDto(saved);
    }

    /**
     * Applies a partial update to a task.
     *
     * <p>A {@code null} field keeps the current value. An empty description
     * clears the description.
     *
     * @param taskId  UUID of the task; must not be {@code null}.
     * @param userId  UUID of the authenticated caller; must be an
     *                {@code EDITOR} or {@code ADMIN} of the workspace.
     * @param request partial update body.
     * @return the updated task.
     * @throws ResourceNotFoundException when the task is missing or the caller
     *                                   is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is a {@code VIEWER}.
     * @throws IllegalArgumentException  when a field value is not valid.
     */
    @Transactional
    public TaskDto update(UUID taskId, UUID userId, UpdateTaskRequest request) {
        Task task = requireTask(taskId);
        access.requireWrite(task.getList().getBoard().getWorkspace().getId(), userId);

        if (request.getTitle() != null) {
            String title = request.getTitle().trim();
            if (title.isEmpty()) {
                throw new IllegalArgumentException("Task title cannot be blank.");
            }
            if (title.length() > MAX_TITLE_LENGTH) {
                throw new IllegalArgumentException(
                        "Task title cannot exceed " + MAX_TITLE_LENGTH + " characters.");
            }
            task.setTitle(title);
        }
        if (request.getDescription() != null) {
            task.setDescription(normalizeDescription(request.getDescription()));
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getAssigneeId() != null) {
            task.setAssigneeId(resolveAssignee(request.getAssigneeId()));
        }
        if (request.getDueDate() != null) {
            task.setDueDate(request.getDueDate());
        }
        if (request.getIsCompleted() != null) {
            task.setCompleted(request.getIsCompleted());
        }

        Task saved = taskRepository.save(task);
        log.info("User {} updated task {}", userId, taskId);
        return mapper.toTaskDto(saved);
    }

    /**
     * Moves a task to a new position, in the same list or in another list.
     *
     * <p>The target list must belong to the same workspace. An out-of-range
     * position is clamped to the end of the target list. Both the source list
     * and the target list are renumbered to {@code 0..n-1}.
     *
     * @param taskId  UUID of the task; must not be {@code null}.
     * @param userId  UUID of the authenticated caller; must be an
     *                {@code EDITOR} or {@code ADMIN} of the workspace.
     * @param request target list and zero-based index.
     * @return the moved task with its new list and position.
     * @throws ResourceNotFoundException when the task or target list is
     *                                   missing, or the caller is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is a {@code VIEWER}.
     * @throws IllegalArgumentException  when the target list is in another
     *                                   workspace.
     */
    @Transactional
    public TaskDto move(UUID taskId, UUID userId, MoveTaskRequest request) {
        Task task = requireTask(taskId);
        UUID workspaceId = task.getList().getBoard().getWorkspace().getId();
        access.requireWrite(workspaceId, userId);

        TaskList sourceList = task.getList();
        TaskList targetList = listRepository.findById(request.getTargetListId())
                .orElseThrow(() -> new ResourceNotFoundException("Target list not found."));
        if (!targetList.getBoard().getWorkspace().getId().equals(workspaceId)) {
            throw new IllegalArgumentException("Target list is in another workspace.");
        }

        boolean sameList = sourceList.getId().equals(targetList.getId());

        List<Task> sourceRemaining = new ArrayList<>();
        for (Task item : taskRepository.findAllByListIdOrderByPositionAsc(sourceList.getId())) {
            if (!item.getId().equals(task.getId())) {
                sourceRemaining.add(item);
            }
        }

        List<Task> targetTasks = sameList
                ? sourceRemaining
                : new ArrayList<>(taskRepository.findAllByListIdOrderByPositionAsc(targetList.getId()));

        int index = Math.max(0, Math.min(request.getNewPosition(), targetTasks.size()));
        task.setList(targetList);
        targetTasks.add(index, task);

        // Phase 1: temporary negative positions prevent a unique-key clash
        // with rows that still hold their old position in the same list.
        assignTemporaryPositions(targetTasks);
        taskRepository.saveAll(targetTasks);
        if (!sameList) {
            assignTemporaryPositions(sourceRemaining);
            taskRepository.saveAll(sourceRemaining);
        }
        taskRepository.flush();

        // Phase 2: write the final dense order.
        assignFinalPositions(targetTasks);
        taskRepository.saveAll(targetTasks);
        if (!sameList) {
            assignFinalPositions(sourceRemaining);
            taskRepository.saveAll(sourceRemaining);
        }
        taskRepository.flush();

        log.info("User {} moved task {} to list {} at position {}",
                userId, taskId, targetList.getId(), index);
        return mapper.toTaskDto(task);
    }

    /**
     * Deletes a task. Only workspace admins may delete.
     *
     * @param taskId UUID of the task; must not be {@code null}.
     * @param userId UUID of the authenticated caller; must be an
     *               {@code ADMIN} of the workspace.
     * @throws ResourceNotFoundException when the task is missing or the caller
     *                                   is not a member.
     * @throws com.workspace.app.exception.ForbiddenException when the caller
     *                                   is not an {@code ADMIN}.
     */
    @Transactional
    public void delete(UUID taskId, UUID userId) {
        Task task = requireTask(taskId);
        access.requireAdmin(task.getList().getBoard().getWorkspace().getId(), userId);
        taskRepository.delete(task);
        log.info("User {} deleted task {}", userId, taskId);
    }

    /**
     * Writes temporary negative positions to a list of tasks, in list order.
     *
     * @param tasks ordered tasks to renumber; must not be {@code null}.
     */
    private void assignTemporaryPositions(List<Task> tasks) {
        for (int i = 0; i < tasks.size(); i++) {
            tasks.get(i).setPosition(-(i + 1));
        }
    }

    /**
     * Writes the final positions {@code 0..n-1} to a list of tasks, in order.
     *
     * @param tasks ordered tasks to renumber; must not be {@code null}.
     */
    private void assignFinalPositions(List<Task> tasks) {
        for (int i = 0; i < tasks.size(); i++) {
            tasks.get(i).setPosition(i);
        }
    }

    /**
     * Trims a description and turns an empty value into {@code null}.
     *
     * @param raw description from the request, may be {@code null}.
     * @return the cleaned description, or {@code null}.
     * @throws IllegalArgumentException when the description is too long.
     */
    private String normalizeDescription(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (text.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Task description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
        }
        return text;
    }

    /**
     * Checks that an assignee exists before a task refers to it.
     *
     * @param assigneeId UUID of the assignee, may be {@code null}.
     * @return the same UUID when it is valid, or {@code null}.
     * @throws IllegalArgumentException when no user has this ID.
     */
    private UUID resolveAssignee(UUID assigneeId) {
        if (assigneeId == null) {
            return null;
        }
        if (!userRepository.existsById(assigneeId)) {
            throw new IllegalArgumentException("Assignee not found.");
        }
        return assigneeId;
    }

    /**
     * Finds a list or raises a {@code 404} error.
     *
     * @param listId  UUID of the list; may be {@code null}.
     * @param message error message to send when the list is missing.
     * @return the list entity.
     * @throws ResourceNotFoundException when no list has this ID.
     */
    private TaskList requireList(UUID listId, String message) {
        if (listId == null) {
            throw new ResourceNotFoundException(message);
        }
        return listRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException(message));
    }

    /**
     * Finds a task or raises a {@code 404} error.
     *
     * @param taskId UUID of the task; may be {@code null}.
     * @return the task entity.
     * @throws ResourceNotFoundException when no task has this ID.
     */
    private Task requireTask(UUID taskId) {
        if (taskId == null) {
            throw new ResourceNotFoundException("Task not found.");
        }
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }
}
