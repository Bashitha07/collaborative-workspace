package com.workspace.app.service;

import com.workspace.app.dto.BoardDto;
import com.workspace.app.dto.ListDto;
import com.workspace.app.dto.TaskDto;
import com.workspace.app.model.Board;
import com.workspace.app.model.Task;
import com.workspace.app.model.TaskList;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ApiMapper — converts board, list and task entities into outbound DTOs.
 *
 * <p>Architectural responsibility: keep entity-to-DTO mapping in one place so
 * the services do not repeat field-by-field copies. Entities are never sent
 * to clients directly.
 *
 * <p>Thread safety: stateless, so one shared instance is safe.
 *
 * @since 1.0.0
 */
@Component
public class ApiMapper {

    /**
     * Maps a board entity to its DTO.
     *
     * @param board the persisted board; must not be {@code null}.
     * @param lists the ordered lists to attach, or {@code null} when the
     *              caller does not need them.
     * @return the board DTO.
     */
    public BoardDto toBoardDto(Board board, List<ListDto> lists) {
        return BoardDto.builder()
                .id(board.getId())
                .workspaceId(board.getWorkspace().getId())
                .name(board.getName())
                .description(board.getDescription())
                .createdAt(board.getCreatedAt())
                .lists(lists)
                .build();
    }

    /**
     * Maps a list entity to its DTO.
     *
     * @param list  the persisted list; must not be {@code null}.
     * @param tasks the ordered tasks to attach, or {@code null} when the
     *              caller does not need them.
     * @return the list DTO.
     */
    public ListDto toListDto(TaskList list, List<TaskDto> tasks) {
        return ListDto.builder()
                .id(list.getId())
                .boardId(list.getBoard().getId())
                .name(list.getName())
                .position(list.getPosition())
                .tasks(tasks)
                .build();
    }

    /**
     * Maps a task entity to its DTO.
     *
     * @param task the persisted task; must not be {@code null}.
     * @return the task DTO.
     */
    public TaskDto toTaskDto(Task task) {
        return TaskDto.builder()
                .id(task.getId())
                .listId(task.getList().getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .priority(task.getPriority())
                .position(task.getPosition())
                .assigneeId(task.getAssigneeId())
                .dueDate(task.getDueDate())
                .isCompleted(task.isCompleted())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }
}
