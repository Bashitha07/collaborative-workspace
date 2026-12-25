package com.workspace.app.repository;

import com.workspace.app.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Read and write access to {@code public.users} profile rows.
 *
 * <p>Spring Data JPA creates the implementation at startup. The repository is
 * stateless, so one proxy instance is safe to share between threads.
 *
 * @since 1.0.0
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    /**
     * Looks up a user profile by email address.
     *
     * @param email full email address; matched exactly (case-sensitive).
     *              Must not be {@code null}.
     * @return the matching user, or {@link Optional#empty()} when no profile
     *         exists for that email.
     */
    Optional<User> findByEmail(String email);
}
