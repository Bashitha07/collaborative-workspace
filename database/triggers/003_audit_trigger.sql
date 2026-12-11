-- =============================================================================
-- COLLABORATIVE WORKSPACE PLATFORM — AUDIT LOG TRIGGER
-- Migration: 003_audit_trigger.sql
-- Existing databases: apply database/migrations/004_audit_log_workspace.sql,
-- because 001-003 have already run there and will not run again.
-- =============================================================================
-- ARCHITECTURE NOTE:
-- This trigger operates entirely within the PostgreSQL engine. It fires
-- AFTER every UPDATE or DELETE on public.tasks, independent of the
-- application layer. Even if the Spring Boot service is bypassed, the
-- audit record is written. This makes it a tamper-resistant safety net.
--
-- The function captures the full JSONB snapshots of OLD and NEW rows so
-- that any column change — title, status, priority, position — is preserved
-- in the audit_logs table for historical inspection or rollback analysis.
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
    -- -------------------------------------------------------------------------
    -- Determine the acting user.
    -- auth.uid() returns the UUID from the current Supabase JWT session.
    -- If the operation originates from a backend service role or a migration
    -- script, auth.uid() will be NULL — we record that honestly rather than
    -- failing the transaction.
    -- -------------------------------------------------------------------------
    v_changed_by := auth.uid();

    -- -------------------------------------------------------------------------
    -- Branch on the triggering operation.
    -- TG_OP is a Postgres magic variable set to 'INSERT', 'UPDATE', or 'DELETE'.
    -- We only handle UPDATE and DELETE per the trigger definition below, but
    -- the explicit IF block documents intent clearly.
    -- -------------------------------------------------------------------------
    IF TG_OP = 'UPDATE' THEN
        v_action   := 'UPDATE';
        v_old_data := to_jsonb(OLD);   -- Full row snapshot before the mutation
        v_new_data := to_jsonb(NEW);   -- Full row snapshot after the mutation

        -- -----------------------------------------------------------------------
        -- Early-exit guard: do NOT write an audit row if nothing meaningful
        -- changed. Comparing the full JSONB snapshots is the safest approach
        -- because it catches every column without listing them individually.
        -- We strip `updated_at` before comparing because that timestamp always
        -- changes on an UPDATE and would create a spurious audit entry.
        -- -----------------------------------------------------------------------
        IF (v_old_data - 'updated_at') = (v_new_data - 'updated_at') THEN
            RETURN NEW;  -- No substantive change; skip audit insertion
        END IF;

    ELSIF TG_OP = 'DELETE' THEN
        v_action   := 'DELETE';
        v_old_data := to_jsonb(OLD);   -- Full row snapshot of the deleted row
        v_new_data := NULL;            -- Nothing to capture after deletion

    ELSE
        -- Defensive branch: should never be reached with the trigger definition
        -- below, but guards against accidental re-use on INSERT operations.
        RETURN COALESCE(NEW, OLD);
    END IF;

    -- -------------------------------------------------------------------------
    -- Resolve the owning workspace NOW, at write time, and copy it onto the
    -- audit row.
    --
    -- A read-time join cannot work: a DELETE removes the task, so
    -- tasks → lists → boards has no start point. The copied value survives
    -- that. A cascading list or board delete would remove the chain too, which
    -- is why the delete-order triggers at the bottom of this file remove the
    -- tasks first, while lists and boards still exist.
    -- -------------------------------------------------------------------------
    SELECT b.workspace_id INTO v_workspace_id
    FROM public.lists l
    JOIN public.boards b ON b.id = l.board_id
    WHERE l.id = COALESCE(NEW.list_id, OLD.list_id);

    -- -------------------------------------------------------------------------
    -- A workspace delete cascades into boards, lists and tasks. The workspace
    -- row is already gone when this trigger runs, so writing its id would break
    -- the audit_logs.workspace_id foreign key and abort the delete. Guard the
    -- copy: no workspace means no id, and no member remains to read the row.
    -- -------------------------------------------------------------------------
    IF v_workspace_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM public.workspaces w WHERE w.id = v_workspace_id) THEN
        v_workspace_id := NULL;
    END IF;

    -- -------------------------------------------------------------------------
    -- Write the structured audit record.
    -- We use the primary key of the changed row as `record_id` so the entire
    -- history of any task can be retrieved with a simple WHERE record_id = ?
    -- -------------------------------------------------------------------------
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
        COALESCE(OLD.id, NEW.id),       -- Always available on UPDATE and DELETE
        v_action,
        v_old_data,
        v_new_data,
        v_changed_by,
        NOW(),
        v_workspace_id
    );

    -- -------------------------------------------------------------------------
    -- RETURN semantics:
    -- AFTER triggers ignore the return value for data manipulation, but by
    -- convention we return NEW on UPDATE (non-NULL confirms the row is kept)
    -- and OLD on DELETE (the row is already gone; returning OLD is idiomatic).
    -- -------------------------------------------------------------------------
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;

    RETURN NEW;
END;
$$;

-- =============================================================================
-- TRIGGER BINDING: trg_audit_tasks
-- Fires AFTER each row-level UPDATE or DELETE on public.tasks.
-- Using AFTER (rather than BEFORE) ensures the primary operation has already
-- succeeded before we write the audit row, so a failure in audit insertion
-- does NOT silently suppress the original mutation.
--
-- FOR EACH ROW means the function is called once per affected row, giving us
-- access to OLD and NEW records for each individual row change.
-- =============================================================================
DROP TRIGGER IF EXISTS trg_audit_tasks ON public.tasks;

CREATE TRIGGER trg_audit_tasks
    AFTER UPDATE OR DELETE
    ON public.tasks
    FOR EACH ROW
    EXECUTE FUNCTION public.log_task_changes();

-- =============================================================================
-- DELETE ORDER: remove tasks while their list and board still exist
-- =============================================================================
-- WHY THIS EXISTS
-- log_task_changes() copies workspace_id onto each audit row by reading
-- lists → boards. During a cascading list or board delete the parent rows are
-- already removed when the task's AFTER DELETE trigger runs, so the lookup
-- returns NULL and the audit row is written without a workspace. The row would
-- then be invisible to every admin through audit_logs_select_admin.
--
-- A checked example (PostgreSQL 16): deleting a list cascaded into two tasks
-- that had never been updated produced audit rows with workspace_id NULL,
-- because lists was already empty when the trigger ran.
--
-- FIX: delete the children in a BEFORE DELETE trigger, while the parent row is
-- still present. The task trigger then resolves lists → boards as usual. The
-- foreign keys keep ON DELETE CASCADE as a safety net: they now find nothing
-- left to delete.
--
-- Both functions are SECURITY DEFINER for the same reason as the audit trigger:
-- they must work regardless of the caller's RLS grants. Permission to delete a
-- list or board is still checked by its own RLS policy before this fires.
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
