package com.workspace.app.controller;

import com.workspace.app.dto.CreateTaskRequest;
import com.workspace.app.dto.MoveTaskRequest;
import com.workspace.app.dto.TaskDto;
import com.workspace.app.dto.UpdateTaskRequest;
import com.workspace.app.service.TaskService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * TaskController — REST entry point for task (Kanban card) operations.
 *
 * <p>Architectural responsibility: expose the task HTTP routes and translate
 * the validated caller identity into a {@link TaskService} call. The
 * controller owns no business rules and no persistence logic.
 *
 * <p>Thread safety: Spring MVC creates one controller instance. This class has
 * no mutable instance fields.
 *
 * @since 1.0.0
 */
@RestController
@RequestMapping("/api")
public class TaskController {

    private static final Logger log = LoggerFactory.getLogger(TaskController.class);

    private final TaskService taskService;

    /**
     * Constructor injection of the task service.
     *
     * @param taskService the service that holds the task rules; must not be
     *                    {@code null}.
     */
    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    /**
     * Lists the tasks of one list in display order.
     *
     * @param listId UUID of the list from the path.
     * @param userId UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the tasks, or {@code 404} when the list is
     *         missing or the caller is not a member.
     */
    @GetMapping("/lists/{listId}/tasks")
    public ResponseEntity<List<TaskDto>> getTasksOfList(
            @PathVariable UUID listId,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} fetching tasks of list {}", userId, listId);
        return ResponseEntity.ok(taskService.listForList(listId, userId));
    }

    /**
     * Creates a task at the end of a list.
     *
     * @param request JSON body with {@code listId}, {@code title} and optional
     *                fields, validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 201 Created} with the new task, or {@code 403} when the
     *         caller is a {@code VIEWER}.
     */
    @PostMapping("/tasks")
    public ResponseEntity<TaskDto> createTask(
            @Valid @RequestBody CreateTaskRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} creating task '{}'", userId, request.getTitle());
        TaskDto created = taskService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Updates some fields of a task. A field that is not sent stays unchanged.
     *
     * @param taskId  UUID of the task from the path.
     * @param request partial update body, validated by {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the updated task.
     */
    @PatchMapping("/tasks/{taskId}")
    public ResponseEntity<TaskDto> updateTask(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} updating task {}", userId, taskId);
        return ResponseEntity.ok(taskService.update(taskId, userId, request));
    }

    /**
     * Moves a task to a new position in the same list or in another list.
     *
     * @param taskId  UUID of the task from the path.
     * @param request target list and zero-based index, validated by
     *                {@code @Valid}.
     * @param userId  UUID of the authenticated caller from the JWT.
     * @return {@code 200 OK} with the moved task.
     */
    @PostMapping("/tasks/{taskId}/move")
    public ResponseEntity<TaskDto> moveTask(
            @PathVariable UUID taskId,
            @Valid @RequestBody MoveTaskRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} moving task {}", userId, taskId);
        return ResponseEntity.ok(taskService.move(taskId, userId, request));
    }

    /**
     * Deletes a task. Only workspace admins may delete.
     *
     * @param taskId UUID of the task from the path.
     * @param userId UUID of the authenticated caller from the JWT.
     * @return {@code 204 No Content} on success.
     */
    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UUID userId
    ) {
        log.debug("User {} deleting task {}", userId, taskId);
        taskService.delete(taskId, userId);
        return ResponseEntity.noContent().build();
    }
}
