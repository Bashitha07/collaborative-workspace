-- =============================================================================
-- COLLABORATIVE WORKSPACE PLATFORM — INITIAL SCHEMA
-- Migration: 001_initial_schema.sql
-- =============================================================================

-- Enable the pgcrypto extension to generate UUIDs via gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- ENUM TYPE: workspace_role
-- Defines the three permission tiers for workspace membership.
-- Using a native ENUM instead of a CHECK constraint gives us type safety
-- and makes role comparisons in PL/pgSQL triggers and RLS policies cleaner.
-- =============================================================================
CREATE TYPE workspace_role AS ENUM ('ADMIN', 'EDITOR', 'VIEWER');

-- =============================================================================
-- ENUM TYPE: task_priority
-- Explicit priority levels for tasks, ordered from lowest to highest urgency.
-- =============================================================================
CREATE TYPE task_priority AS ENUM ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL');

-- =============================================================================
-- TABLE: users
-- Mirrors Supabase's auth.users table in our public schema.
-- The `id` column intentionally uses the same UUID as auth.uid() so that
-- RLS policies can join directly without a secondary lookup.
-- A trigger on auth.users (managed by Supabase) should populate this table
-- automatically on sign-up.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.users (
    id            UUID PRIMARY KEY,                       -- Matches auth.users.id exactly
    email         TEXT NOT NULL UNIQUE,
    display_name  TEXT,
    avatar_url    TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index on email for fast lookup during auth flows and user searches
CREATE INDEX idx_users_email ON public.users(email);

-- =============================================================================
-- TABLE: workspaces
-- Top-level organisational containers. Each workspace is independently
-- isolated; a user can belong to many workspaces via workspace_members.
-- `owner_id` denotes the creator and is retained even if they later leave
-- the workspace_members bridge table, which is why we use SET NULL rather
-- than CASCADE on delete of the user.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.workspaces (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        TEXT NOT NULL,
    description TEXT,
    owner_id    UUID REFERENCES public.users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index on owner_id: we frequently query "all workspaces owned by user X"
CREATE INDEX idx_workspaces_owner_id ON public.workspaces(owner_id);

-- =============================================================================
-- TABLE: workspace_members
-- Bridge (junction) table implementing the many-to-many relationship between
-- users and workspaces. The composite UNIQUE constraint prevents duplicate
-- memberships and acts as a natural candidate key.
-- ON DELETE CASCADE on both FKs: if a user or workspace is deleted, the
-- membership row becomes meaningless and should be removed automatically.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.workspace_members (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL REFERENCES public.workspaces(id) ON DELETE CASCADE,
    user_id      UUID NOT NULL REFERENCES public.users(id)      ON DELETE CASCADE,
    role         workspace_role NOT NULL DEFAULT 'VIEWER',
    joined_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_workspace_member UNIQUE (workspace_id, user_id)
);

-- Composite index matching the UNIQUE constraint — Postgres creates one
-- automatically for the constraint, but we add an explicit covering index
-- to also serve the most common query pattern (look up by user_id alone).
CREATE INDEX idx_workspace_members_workspace_id ON public.workspace_members(workspace_id);
CREATE INDEX idx_workspace_members_user_id      ON public.workspace_members(user_id);

-- =============================================================================
-- TABLE: boards
-- Kanban boards live inside a workspace. Multiple boards per workspace are
-- allowed (e.g., "Engineering", "Marketing").
-- CASCADE delete: removing a workspace removes all its boards automatically.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.boards (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL REFERENCES public.workspaces(id) ON DELETE CASCADE,
    name         TEXT NOT NULL,
    description  TEXT,
    created_by   UUID REFERENCES public.users(id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Most board queries filter by workspace first; this index is critical for
-- any JOIN or WHERE clause involving workspace_id.
CREATE INDEX idx_boards_workspace_id ON public.boards(workspace_id);
CREATE INDEX idx_boards_created_by   ON public.boards(created_by);

-- =============================================================================
-- TABLE: lists
-- Ordered columns within a board (e.g., "To Do", "In Progress", "Done").
-- `position` is an integer ordering index allowing drag-and-drop resequencing
-- without renumbering all siblings — we use a sparse integer strategy.
-- CASCADE delete: removing a board removes all its lists.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.lists (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    board_id   UUID NOT NULL REFERENCES public.boards(id) ON DELETE CASCADE,
    name       TEXT NOT NULL,
    position   INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    -- Enforce unique ordering within a board
    CONSTRAINT uq_list_position UNIQUE (board_id, position)
);

-- The (board_id, position) index covers ordered fetches like
-- "SELECT * FROM lists WHERE board_id = ? ORDER BY position ASC"
CREATE INDEX idx_lists_board_id          ON public.lists(board_id);
CREATE INDEX idx_lists_board_id_position ON public.lists(board_id, position);

-- =============================================================================
-- TABLE: tasks
-- The core entity of the application. Each task belongs to a list and
-- carries rich metadata: markdown description, typed priority, and an
-- explicit `position` integer for drag-and-drop ordering within a list.
-- assignee_id uses SET NULL so tasks survive the departure of a user.
-- CASCADE delete: removing a list removes all its tasks.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.tasks (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    list_id      UUID NOT NULL REFERENCES public.lists(id) ON DELETE CASCADE,
    title        TEXT NOT NULL,
    description  TEXT,                          -- Stored as raw Markdown
    priority     task_priority NOT NULL DEFAULT 'MEDIUM',
    position     INTEGER NOT NULL DEFAULT 0,    -- Ordering index within list
    assignee_id  UUID REFERENCES public.users(id) ON DELETE SET NULL,
    created_by   UUID REFERENCES public.users(id) ON DELETE SET NULL,
    due_date     TIMESTAMPTZ,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    -- Enforce unique ordering within a list
    CONSTRAINT uq_task_position UNIQUE (list_id, position)
);

-- list_id is the primary FK and most frequent filter
CREATE INDEX idx_tasks_list_id            ON public.tasks(list_id);
-- (list_id, position) covers ordered fetches within a list
CREATE INDEX idx_tasks_list_id_position   ON public.tasks(list_id, position);
-- Supports "all tasks assigned to user X" dashboard queries
CREATE INDEX idx_tasks_assignee_id        ON public.tasks(assignee_id);
-- Supports priority-filtered views
CREATE INDEX idx_tasks_priority           ON public.tasks(priority);
-- Partial index: only index incomplete tasks — completed tasks are rarely
-- re-queried and this keeps the active index small and fast
CREATE INDEX idx_tasks_incomplete         ON public.tasks(list_id) WHERE is_completed = FALSE;

-- =============================================================================
-- TABLE: audit_logs
-- Append-only system log. Rows are inserted exclusively by database triggers
-- and should never be updated or deleted by application code.
-- `changed_by` uses SET NULL so logs survive user deletion, preserving the
-- historical audit trail.
-- `workspace_id` is a deliberate copy, not a join: the trigger stamps it at
-- write time. A DELETE removes the task, and a cascading list/board delete
-- removes the parent chain too, so a read-time join would lose the workspace.
-- SET NULL keeps the history if the whole workspace is deleted.
-- =============================================================================
CREATE TABLE IF NOT EXISTS public.audit_logs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    table_name   TEXT NOT NULL,
    record_id    UUID NOT NULL,       -- The PK of the changed row
    action       TEXT NOT NULL,       -- 'UPDATE' | 'DELETE'
    old_data     JSONB,               -- Full row snapshot before the change
    new_data     JSONB,               -- Full row snapshot after the change (NULL on DELETE)
    changed_by   UUID REFERENCES public.users(id) ON DELETE SET NULL,
    changed_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    -- Owning workspace, resolved by log_task_changes() when the row is written
    workspace_id UUID REFERENCES public.workspaces(id) ON DELETE SET NULL
);

-- Databases created before workspace_id was added: CREATE TABLE IF NOT EXISTS
-- above is a no-op there, so add the column explicitly.
ALTER TABLE public.audit_logs
    ADD COLUMN IF NOT EXISTS workspace_id UUID REFERENCES public.workspaces(id) ON DELETE SET NULL;

-- record_id index: look up the full history of any specific task
CREATE INDEX idx_audit_logs_record_id  ON public.audit_logs(record_id);
-- changed_by index: "show me all changes made by user X"
CREATE INDEX idx_audit_logs_changed_by ON public.audit_logs(changed_by);
-- changed_at index: supports time-range queries on the audit log
CREATE INDEX idx_audit_logs_changed_at ON public.audit_logs(changed_at DESC);
-- "show me this workspace's audit trail" — the RLS policy filters on this column
CREATE INDEX IF NOT EXISTS idx_audit_logs_workspace_id ON public.audit_logs(workspace_id);

-- =============================================================================
-- HELPER FUNCTION: update_updated_at_column
-- A reusable trigger function that stamps `updated_at` on every row mutation.
-- Attaching this to every table eliminates duplicated logic.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.update_updated_at_column()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$;

-- Attach the timestamp function to every mutable table
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON public.users
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

CREATE TRIGGER trg_workspaces_updated_at
    BEFORE UPDATE ON public.workspaces
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

CREATE TRIGGER trg_boards_updated_at
    BEFORE UPDATE ON public.boards
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

CREATE TRIGGER trg_lists_updated_at
    BEFORE UPDATE ON public.lists
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

CREATE TRIGGER trg_tasks_updated_at
    BEFORE UPDATE ON public.tasks
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

-- =============================================================================
-- HELPER FUNCTION: handle_new_user
-- Automatically mirrors a new Supabase auth user into public.users.
-- Attach this as a trigger on auth.users in your Supabase project via
-- the Dashboard > Database > Triggers UI, or via the Supabase CLI.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER          -- Runs with elevated rights to write to public.users
SET search_path = public
AS $$
BEGIN
    INSERT INTO public.users (id, email, display_name)
    VALUES (
        NEW.id,
        NEW.email,
        COALESCE(NEW.raw_user_meta_data->>'display_name', split_part(NEW.email, '@', 1))
    )
    ON CONFLICT (id) DO NOTHING;  -- Idempotent: safe to call multiple times
    RETURN NEW;
END;
$$;
