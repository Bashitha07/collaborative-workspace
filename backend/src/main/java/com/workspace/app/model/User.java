package com.workspace.app.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * User profile row in {@code public.users}.
 *
 * <p>Rows are created by a trigger on {@code auth.users}, so the {@code id}
 * always equals the Supabase Auth user UUID. The backend never inserts users
 * directly; it only reads and updates profile fields. The class is public
 * because the user repository in another package uses it.
 *
 * @since 1.0.0
 */
@Entity
@Table(name = "users", schema = "public")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    /** Primary key. Same value as {@code auth.users.id}; never null. */
    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    /** Unique login email. Never null. */
    @Column(nullable = false, unique = true)
    private String email;

    /** Display name shown on cards and in the members tab. May be null. */
    @Column(name = "display_name")
    private String displayName;

    /** Avatar image URL. May be null. */
    @Column(name = "avatar_url")
    private String avatarUrl;

    /** Row creation time. Set by Hibernate on insert; never updated. */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Time of the last profile update. Set by Hibernate on every update. */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
