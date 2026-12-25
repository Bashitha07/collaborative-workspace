package com.workspace.app.model;

/**
 * Priority of a task.
 *
 * <p>Must match the PostgreSQL {@code task_priority} enum exactly, because
 * values are stored as strings. {@code LOW} sorts first and {@code CRITICAL}
 * last in the natural enum order used by the repository queries.
 *
 * @since 1.0.0
 */
public enum TaskPriority {
    LOW, MEDIUM, HIGH, CRITICAL
}
