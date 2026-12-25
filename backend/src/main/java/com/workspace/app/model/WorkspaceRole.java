package com.workspace.app.model;

/**
 * Role of a member inside one workspace.
 *
 * <p>{@code ADMIN} manages members and content, {@code EDITOR} changes
 * content, {@code VIEWER} reads only. These values must match the PostgreSQL
 * {@code workspace_role} enum exactly, because the value is stored as a
 * string and the RLS policies compare it by name.
 *
 * @since 1.0.0
 */
public enum WorkspaceRole {
    ADMIN, EDITOR, VIEWER
}
