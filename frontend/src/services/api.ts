// src/services/api.ts
// =============================================================================
// API SERVICE — authenticated HTTP client for the Java Spring Boot backend
// =============================================================================
// All requests to the backend must carry the Supabase access_token in the
// Authorization header. This module centralises that logic so individual
// components never need to manually retrieve or inject the token.
//
// Architecture note:
//   React ──(access_token)──► Java Spring Boot ──(verified UUID)──► PostgreSQL
//
// The access_token is issued by Supabase Auth and signed with the project's
// JWT secret. The Java SupabaseJwtFilter validates the signature and extracts
// the user's UUID, making it available to all controller methods via
// @AuthenticationPrincipal.
// =============================================================================

import { supabase } from '../supabaseClient';

// Base URL of the Java Spring Boot server.
// In development this points to localhost:8080/api.
// Override with VITE_API_BASE_URL in production.
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

// =============================================================================
// TYPES
// =============================================================================

export interface Workspace {
  id: string;
  name: string;
  description: string | null;
  ownerId: string;
  createdAt: string;
}

export interface Board {
  id: string;
  workspaceId: string;
  name: string;
  description: string | null;
  createdAt: string;
}

export interface TaskList {
  id: string;
  boardId: string;
  name: string;
  position: number;
  tasks: Task[];
}

export interface Task {
  id: string;
  listId: string;
  title: string;
  description: string | null;
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  position: number;
  assigneeId: string | null;
  dueDate: string | null;
  isCompleted: boolean;
}

// =============================================================================
// CORE FETCH HELPER
// =============================================================================

/**
 * Retrieves the current Supabase session and extracts the access_token,
 * then fires a fetch request with that token in the Authorization header.
 *
 * @throws {Error} if the user is not authenticated (no active session)
 * @throws {Error} if the HTTP response is not 2xx
 */
async function authenticatedFetch<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  // Retrieve the active session from Supabase's local storage cache.
  // This call is synchronous if the session is already cached, or
  // triggers a token refresh if the access_token is about to expire.
  const { data: { session }, error: sessionError } = await supabase.auth.getSession();

  if (sessionError || !session) {
    throw new Error('User is not authenticated. Please sign in first.');
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      // Inject the Supabase JWT into the Authorization header.
      // The Java SupabaseJwtFilter will extract and validate this token.
      'Authorization': `Bearer ${session.access_token}`,
      ...(options.headers ?? {}),
    },
  });

  if (!response.ok) {
    // Attempt to parse a structured error body from the Spring backend
    const errorBody = await response.json().catch(() => null);
    const message = errorBody?.message ?? `HTTP ${response.status}: ${response.statusText}`;
    throw new Error(message);
  }

  // Return void for 204 No Content responses
  if (response.status === 204) {
    return undefined as unknown as T;
  }

  return response.json() as Promise<T>;
}

// =============================================================================
// WORKSPACE API
// =============================================================================

export const workspaceApi = {
  /** Fetch all workspaces the current user is a member of */
  getAll: () =>
    authenticatedFetch<Workspace[]>('/api/workspaces'),

  /** Fetch a single workspace by ID */
  getById: (id: string) =>
    authenticatedFetch<Workspace>(`/api/workspaces/${id}`),

  /** Create a new workspace */
  create: (name: string, description?: string) =>
    authenticatedFetch<Workspace>('/api/workspaces', {
      method: 'POST',
      body: JSON.stringify({ name, description }),
    }),

  /** Rename or update workspace metadata */
  update: (id: string, patch: Partial<Pick<Workspace, 'name' | 'description'>>) =>
    authenticatedFetch<Workspace>(`/api/workspaces/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),

  /** Permanently delete a workspace (ADMIN only) */
  delete: (id: string) =>
    authenticatedFetch<void>(`/api/workspaces/${id}`, { method: 'DELETE' }),
};

// =============================================================================
// BOARD API
// =============================================================================

export const boardApi = {
  getAllForWorkspace: (workspaceId: string) =>
    authenticatedFetch<Board[]>(`/api/workspaces/${workspaceId}/boards`),

  getById: (boardId: string) =>
    authenticatedFetch<Board>(`/api/boards/${boardId}`),

  create: (workspaceId: string, name: string, description?: string) =>
    authenticatedFetch<Board>('/api/boards', {
      method: 'POST',
      body: JSON.stringify({ workspaceId, name, description }),
    }),
};

// =============================================================================
// TASK API
// =============================================================================

export const taskApi = {
  /** Fetch all tasks in a list, ordered by position */
  getAllForList: (listId: string) =>
    authenticatedFetch<Task[]>(`/api/lists/${listId}/tasks`),

  /** Update task fields (title, priority, assignee, etc.) */
  update: (taskId: string, patch: Partial<Omit<Task, 'id' | 'listId'>>) =>
    authenticatedFetch<Task>(`/api/tasks/${taskId}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),

  /** Move a task to a different list or position (drag-and-drop) */
  move: (taskId: string, targetListId: string, newPosition: number) =>
    authenticatedFetch<Task>(`/api/tasks/${taskId}/move`, {
      method: 'POST',
      body: JSON.stringify({ targetListId, newPosition }),
    }),

  /** Delete a task (ADMIN only) */
  delete: (taskId: string) =>
    authenticatedFetch<void>(`/api/tasks/${taskId}`, { method: 'DELETE' }),
};
