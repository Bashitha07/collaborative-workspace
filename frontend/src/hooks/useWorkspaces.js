// src/hooks/useWorkspaces.js
// =============================================================================
// useWorkspaces — data-fetching hook for workspace list
// =============================================================================

import { useState, useEffect, useCallback } from 'react';
import { workspaceApi } from '../services/api.js';

/**
 * Fetches all workspaces for the current user and exposes loading/error state.
 * Re-fetching is triggered by calling the returned `refetch` function.
 */
export function useWorkspaces() {
  const [workspaces, setWorkspaces] = useState([]);
  const [loading, setLoading]       = useState(true);
  const [error, setError]           = useState(null);

  const fetchWorkspaces = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await workspaceApi.getAll();
      setWorkspaces(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load workspaces');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchWorkspaces();
  }, [fetchWorkspaces]);

  return { workspaces, loading, error, refetch: fetchWorkspaces };
}
