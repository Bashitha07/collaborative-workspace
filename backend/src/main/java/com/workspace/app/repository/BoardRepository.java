package com.workspace.app.repository;

import com.workspace.app.model.Board;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Read and write access to {@code public.boards}.
 *
 * <p>Spring Data JPA creates the implementation at startup. The proxy is
 * stateless and safe to share between threads.
 *
 * @since 1.0.0
 */
@Repository
public interface BoardRepository extends JpaRepository<Board, UUID> {

    /**
     * Lists the boards of one workspace in creation order.
     *
     * @param workspaceId UUID of the workspace; must not be {@code null}.
     * @return boards oldest first. Empty when the workspace has no boards.
     */
    List<Board> findAllByWorkspaceIdOrderByCreatedAtAsc(UUID workspaceId);
}
