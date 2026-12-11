-- =============================================================================
-- COLLABORATIVE WORKSPACE PLATFORM — AUDIT LOG WORKSPACE SCOPE
-- Migration: 004_audit_log_workspace.sql
-- =============================================================================
-- WHY THIS FILE EXISTS
-- The audit_logs.workspace_id column, the write-time copy in
-- log_task_changes(), the delete-order triggers and the new
-- audit_logs_select_admin policy were added to 001, 002 and 003 in place.
-- A database that already ran those three files will never pick the changes
-- up again, so its audit rows have no workspace and stay unreadable.
--
-- Apply this file once to every existing database:
--   psql "$DATABASE_URL" -f database/migrations/004_audit_log_workspace.sql
--
-- The file is idempotent. Running it again is safe.
-- It can also run on a fresh database after 001–003 without error.
-- =============================================================================

BEGIN;

-- =============================================================================
-- 1. COLUMN
-- Adds the copied workspace id. ON DELETE SET NULL keeps the audit history if
-- the whole workspace is deleted, in the same way changed_by does.
-- =============================================================================
ALTER TABLE public.audit_logs
    ADD COLUMN IF NOT EXISTS workspace_id UUID
        REFERENCES public.workspaces(id) ON DELETE SET NULL;

-- The RLS policy filters on this column, so it needs its own index.
CREATE INDEX IF NOT EXISTS idx_audit_logs_workspace_id
    ON public.audit_logs(workspace_id);

-- =============================================================================
-- 2. BACKFILL
-- Every row written before this migration has workspace_id NULL.
-- Pass 1 uses the snapshot the trigger stored. The list may still exist even
-- after the task is gone, and a board delete cascades the lists away, so this
-- pass keeps the rows it can still resolve.
-- =============================================================================
UPDATE public.audit_logs a
SET workspace_id = b.workspace_id
FROM public.lists l
JOIN public.boards b ON b.id = l.board_id
WHERE a.workspace_id IS NULL
  AND l.id = COALESCE(
                 a.new_data ->> 'list_id',
                 a.old_data ->> 'list_id'
             )::uuid;

-- Pass 2 covers rows the snapshot cannot resolve: the task still exists but
-- its old list was moved or removed. The live task holds the current list.
UPDATE public.audit_logs a
SET workspace_id = b.workspace_id
FROM public.tasks t
JOIN public.lists l  ON l.id = t.list_id
JOIN public.boards b ON b.id = l.board_id
WHERE a.workspace_id IS NULL
  AND t.id = a.record_id;

-- Rows whose task, list and board are all gone stay NULL. No member is left
-- to read them, so the policy hides them from application users.

-- =============================================================================
-- 3. TRIGGER: log_task_changes()
-- Same body as database/triggers/003_audit_trigger.sql. It resolves the
-- workspace from lists → boards at write time and copies it onto the row.
-- CREATE OR REPLACE updates the deployed function in place.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.log_task_changes()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER        -- Bypass RLS so the trigger can always write audit rows
SET search_path = public
AS $$
DECLARE
    v_changed_by  UUID;
    v_action      TEXT;
    v_old_data    JSONB;
    v_new_data    JSONB;
    v_workspace_id UUID;
BEGIN
    -- Determine the acting user.
    -- auth.uid() returns the UUID from the current Supabase JWT session.
    -- A backend service role or a migration script has no session, so
    -- auth.uid() is NULL — record that honestly rather than fail.
    v_changed_by := auth.uid();

    IF TG_OP = 'UPDATE' THEN
        v_action   := 'UPDATE';
        v_old_data := to_jsonb(OLD);
        v_new_data := to_jsonb(NEW);

        -- Do not write a row if nothing meaningful changed. `updated_at`
        -- always moves on UPDATE, so strip it before the comparison.
        IF (v_old_data - 'updated_at') = (v_new_data - 'updated_at') THEN
            RETURN NEW;
        END IF;

    ELSIF TG_OP = 'DELETE' THEN
        v_action   := 'DELETE';
        v_old_data := to_jsonb(OLD);
        v_new_data := NULL;

    ELSE
        -- Defensive branch: the trigger below never fires on INSERT.
        RETURN COALESCE(NEW, OLD);
    END IF;

    -- Resolve the owning workspace NOW, while the task still exists, and copy
    -- it onto the audit row. A read-time join cannot start once the task is
    -- deleted, which is why the value is copied.
    SELECT b.workspace_id INTO v_workspace_id
    FROM public.lists l
    JOIN public.boards b ON b.id = l.board_id
    WHERE l.id = COALESCE(NEW.list_id, OLD.list_id);

    -- A workspace delete cascades into boards, lists and tasks. The workspace
    -- row is already gone when this trigger runs, so writing its id would
    -- break the foreign key and abort the delete. Guard the copy.
    IF v_workspace_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM public.workspaces w WHERE w.id = v_workspace_id) THEN
        v_workspace_id := NULL;
    END IF;

    INSERT INTO public.audit_logs (
        table_name,
        record_id,
        action,
        old_data,
        new_data,
        changed_by,
        changed_at,
        workspace_id
    )
    VALUES (
        TG_TABLE_NAME,                  -- 'tasks'
        COALESCE(OLD.id, NEW.id),       -- Available on UPDATE and DELETE
        v_action,
        v_old_data,
        v_new_data,
        v_changed_by,
        NOW(),
        v_workspace_id
    );

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_audit_tasks ON public.tasks;

CREATE TRIGGER trg_audit_tasks
    AFTER UPDATE OR DELETE
    ON public.tasks
    FOR EACH ROW
    EXECUTE FUNCTION public.log_task_changes();

-- =============================================================================
-- 4. DELETE ORDER
-- During a cascading list or board delete the parent rows are already removed
-- when the task's AFTER DELETE trigger runs. The lookup would then return NULL
-- and the audit row would have no workspace. These BEFORE DELETE triggers
-- remove the children first, while the parent row is still present.
-- The ON DELETE CASCADE foreign keys stay as a safety net; they find nothing
-- left to delete.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.delete_tasks_with_list()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    DELETE FROM public.tasks WHERE list_id = OLD.id;
    RETURN OLD;
END;
$$;

CREATE OR REPLACE FUNCTION public.delete_lists_with_board()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    -- Deleting a list fires the trigger above, which removes that list's tasks.
    DELETE FROM public.lists WHERE board_id = OLD.id;
    RETURN OLD;
END;
$$;

DROP TRIGGER IF EXISTS trg_delete_tasks_with_list ON public.lists;
CREATE TRIGGER trg_delete_tasks_with_list
    BEFORE DELETE
    ON public.lists
    FOR EACH ROW
    EXECUTE FUNCTION public.delete_tasks_with_list();

DROP TRIGGER IF EXISTS trg_delete_lists_with_board ON public.boards;
CREATE TRIGGER trg_delete_lists_with_board
    BEFORE DELETE
    ON public.boards
    FOR EACH ROW
    EXECUTE FUNCTION public.delete_lists_with_board();

-- =============================================================================
-- 5. POLICY
-- Read the copied column. No join, so the row stays readable after its task,
-- its list or its board is deleted. is_workspace_member returns false for
-- NULL, so unscoped rows stay hidden from application users.
-- =============================================================================
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "audit_logs_select_admin" ON public.audit_logs;

CREATE POLICY "audit_logs_select_admin"
ON public.audit_logs
FOR SELECT
USING (
    public.is_workspace_member(audit_logs.workspace_id, ARRAY['ADMIN']::workspace_role[])
);

COMMIT;
