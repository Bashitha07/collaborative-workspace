-- =============================================================================
-- COLLABORATIVE WORKSPACE PLATFORM — AUDIT LOG TRIGGER
-- Migration: 003_audit_trigger.sql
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
        changed_at
    )
    VALUES (
        TG_TABLE_NAME,                  -- 'tasks'
        COALESCE(OLD.id, NEW.id),       -- Always available on UPDATE and DELETE
        v_action,
        v_old_data,
        v_new_data,
        v_changed_by,
        NOW()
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
