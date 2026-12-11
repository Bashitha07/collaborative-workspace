-- =============================================================================
-- COLLABORATIVE WORKSPACE PLATFORM — ROW-LEVEL SECURITY POLICIES
-- Migration: 002_rls_policies.sql
-- Existing databases: apply database/migrations/004_audit_log_workspace.sql,
-- because 001-003 have already run there and will not run again.
-- =============================================================================
-- ARCHITECTURE NOTE:
-- RLS policies are the last line of defence at the database layer. Even if
-- a bug in the application layer constructs an incorrect query, these policies
-- prevent a user from reading or mutating rows they do not own.
--
-- Each policy is evaluated PER ROW for every query. Supabase automatically
-- sets auth.uid() to the authenticated user's UUID from the JWT on every
-- connection, which is what our USING/WITH CHECK clauses rely on.
-- =============================================================================

-- =============================================================================
-- ENABLE RLS ON ALL APPLICATION TABLES
-- Tables with RLS enabled deny ALL access by default; we then grant back
-- only what is explicitly permitted through named policies below.
-- =============================================================================
ALTER TABLE public.workspaces         ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.workspace_members  ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.boards             ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.lists              ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tasks              ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs         ENABLE ROW LEVEL SECURITY;

-- =============================================================================
-- HELPER: is_workspace_member(workspace_id, required_role[])
-- A reusable security function that checks whether the currently authenticated
-- user is a member of a given workspace AND holds one of the specified roles.
-- Declaring it STABLE + SECURITY DEFINER lets Postgres cache the result
-- within a single query and bypasses any RLS on workspace_members itself.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.is_workspace_member(
    p_workspace_id UUID,
    p_roles        workspace_role[]
)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.workspace_members wm
        WHERE wm.workspace_id = p_workspace_id
          AND wm.user_id      = auth.uid()
          AND wm.role         = ANY(p_roles)
    );
$$;

-- =============================================================================
-- POLICIES: workspaces
-- =============================================================================

-- SELECT: A user can see a workspace only if they are a member (any role)
CREATE POLICY "workspace_select_members"
ON public.workspaces
FOR SELECT
USING (
    public.is_workspace_member(id, ARRAY['ADMIN','EDITOR','VIEWER']::workspace_role[])
);

-- INSERT: Any authenticated user may create a workspace (they become ADMIN
-- via an AFTER INSERT trigger that adds them to workspace_members)
CREATE POLICY "workspace_insert_authenticated"
ON public.workspaces
FOR INSERT
WITH CHECK ( auth.uid() IS NOT NULL );

-- UPDATE: Only ADMIN members may rename or change workspace metadata
CREATE POLICY "workspace_update_admin_only"
ON public.workspaces
FOR UPDATE
USING (
    public.is_workspace_member(id, ARRAY['ADMIN']::workspace_role[])
)
WITH CHECK (
    public.is_workspace_member(id, ARRAY['ADMIN']::workspace_role[])
);

-- DELETE: Only ADMIN members may delete the entire workspace
CREATE POLICY "workspace_delete_admin_only"
ON public.workspaces
FOR DELETE
USING (
    public.is_workspace_member(id, ARRAY['ADMIN']::workspace_role[])
);

-- =============================================================================
-- POLICIES: workspace_members
-- =============================================================================

-- SELECT: Members can see who else is in their workspaces
CREATE POLICY "wm_select_members"
ON public.workspace_members
FOR SELECT
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN','EDITOR','VIEWER']::workspace_role[])
);

-- INSERT: Only ADMINs may invite new members
CREATE POLICY "wm_insert_admin_only"
ON public.workspace_members
FOR INSERT
WITH CHECK (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN']::workspace_role[])
);

-- UPDATE: Only ADMINs may change a member's role
CREATE POLICY "wm_update_admin_only"
ON public.workspace_members
FOR UPDATE
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN']::workspace_role[])
)
WITH CHECK (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN']::workspace_role[])
);

-- DELETE: ADMINs may remove members; users may remove themselves
CREATE POLICY "wm_delete_admin_or_self"
ON public.workspace_members
FOR DELETE
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN']::workspace_role[])
    OR user_id = auth.uid()
);

-- =============================================================================
-- POLICIES: boards
-- The board's workspace_id is the root anchor for all permission checks.
-- =============================================================================

-- SELECT: Any workspace member may view boards
CREATE POLICY "boards_select_members"
ON public.boards
FOR SELECT
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN','EDITOR','VIEWER']::workspace_role[])
);

-- INSERT: Only ADMINs and EDITORs may create new boards
CREATE POLICY "boards_insert_editor_admin"
ON public.boards
FOR INSERT
WITH CHECK (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
);

-- UPDATE: Only ADMINs and EDITORs may rename or modify boards
CREATE POLICY "boards_update_editor_admin"
ON public.boards
FOR UPDATE
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
)
WITH CHECK (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
);

-- DELETE: Only ADMINs may delete an entire board
CREATE POLICY "boards_delete_admin_only"
ON public.boards
FOR DELETE
USING (
    public.is_workspace_member(workspace_id, ARRAY['ADMIN']::workspace_role[])
);

-- =============================================================================
-- POLICIES: lists
-- Lists don't store workspace_id directly, so we join through boards.
-- The subquery is inlined and Postgres' planner handles it efficiently
-- because boards.workspace_id is indexed.
-- =============================================================================

CREATE POLICY "lists_select_members"
ON public.lists
FOR SELECT
USING (
    EXISTS (
        SELECT 1 FROM public.boards b
        WHERE b.id = lists.board_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR','VIEWER']::workspace_role[])
    )
);

CREATE POLICY "lists_insert_editor_admin"
ON public.lists
FOR INSERT
WITH CHECK (
    EXISTS (
        SELECT 1 FROM public.boards b
        WHERE b.id = lists.board_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
);

CREATE POLICY "lists_update_editor_admin"
ON public.lists
FOR UPDATE
USING (
    EXISTS (
        SELECT 1 FROM public.boards b
        WHERE b.id = lists.board_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1 FROM public.boards b
        WHERE b.id = lists.board_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
);

CREATE POLICY "lists_delete_admin_only"
ON public.lists
FOR DELETE
USING (
    EXISTS (
        SELECT 1 FROM public.boards b
        WHERE b.id = lists.board_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN']::workspace_role[])
    )
);

-- =============================================================================
-- POLICIES: tasks
-- Tasks join through lists → boards to reach workspace_id.
-- =============================================================================

CREATE POLICY "tasks_select_members"
ON public.tasks
FOR SELECT
USING (
    EXISTS (
        SELECT 1
        FROM public.lists l
        JOIN public.boards b ON b.id = l.board_id
        WHERE l.id = tasks.list_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR','VIEWER']::workspace_role[])
    )
);

CREATE POLICY "tasks_insert_editor_admin"
ON public.tasks
FOR INSERT
WITH CHECK (
    EXISTS (
        SELECT 1
        FROM public.lists l
        JOIN public.boards b ON b.id = l.board_id
        WHERE l.id = tasks.list_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
);

CREATE POLICY "tasks_update_editor_admin"
ON public.tasks
FOR UPDATE
USING (
    EXISTS (
        SELECT 1
        FROM public.lists l
        JOIN public.boards b ON b.id = l.board_id
        WHERE l.id = tasks.list_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1
        FROM public.lists l
        JOIN public.boards b ON b.id = l.board_id
        WHERE l.id = tasks.list_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN','EDITOR']::workspace_role[])
    )
);

CREATE POLICY "tasks_delete_admin_only"
ON public.tasks
FOR DELETE
USING (
    EXISTS (
        SELECT 1
        FROM public.lists l
        JOIN public.boards b ON b.id = l.board_id
        WHERE l.id = tasks.list_id
          AND public.is_workspace_member(b.workspace_id, ARRAY['ADMIN']::workspace_role[])
    )
);

-- =============================================================================
-- POLICIES: audit_logs
-- Audit logs are readable by ADMIN members of the relevant workspace.
-- They are INSERT-only from triggers (SECURITY DEFINER), so no INSERT policy
-- is needed for regular users. No UPDATE or DELETE is ever permitted.
-- =============================================================================

-- Backfill rows written before audit_logs.workspace_id existed, so earlier
-- history stays readable. The snapshot still holds list_id while the list
-- exists. Runs as the migration owner, which is not subject to RLS on this
-- table. Rows whose list is already gone stay NULL.
UPDATE public.audit_logs a
SET workspace_id = b.workspace_id
FROM public.lists l
JOIN public.boards b ON b.id = l.board_id
WHERE a.workspace_id IS NULL
  AND l.id = COALESCE(
                 a.new_data ->> 'list_id',
                 a.old_data ->> 'list_id'
             )::uuid;

-- The workspace is read from the column log_task_changes() stamped at write
-- time. No join is involved, so a row stays readable after its task, its list
-- or its board is deleted. is_workspace_member returns false for NULL, so rows
-- the trigger could not scope stay hidden from app users.
DROP POLICY IF EXISTS "audit_logs_select_admin" ON public.audit_logs;

CREATE POLICY "audit_logs_select_admin"
ON public.audit_logs
FOR SELECT
USING (
    public.is_workspace_member(audit_logs.workspace_id, ARRAY['ADMIN']::workspace_role[])
);
