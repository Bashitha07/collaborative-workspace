// src/components/workspace/WorkspaceList.tsx
import React from 'react';
import { useWorkspaces } from '../../hooks/useWorkspaces';
import { useAuth } from '../../context/AuthContext';

/**
 * WorkspaceList — displays all workspaces the signed-in user belongs to.
 * Demonstrates the end-to-end flow:
 *   1. useAuth() retrieves the session (which contains the access_token)
 *   2. useWorkspaces() calls the Java API with the token in the header
 *   3. Java validates the JWT, returns workspaces filtered by RLS
 */
export function WorkspaceList() {
  const { user, signOut }             = useAuth();
  const { workspaces, loading, error, refetch } = useWorkspaces();

  if (loading) return <p style={styles.loading}>Loading workspaces…</p>;
  if (error)   return (
    <div>
      <p style={styles.error}>Error: {error}</p>
      <button onClick={refetch} style={styles.retryBtn}>Retry</button>
    </div>
  );

  return (
    <div style={styles.container}>
      <header style={styles.header}>
        <h1 style={styles.title}>Your Workspaces</h1>
        <div style={styles.userInfo}>
          <span style={styles.email}>{user?.email}</span>
          <button onClick={signOut} style={styles.signOutBtn}>Sign Out</button>
        </div>
      </header>

      {workspaces.length === 0 ? (
        <p style={styles.empty}>No workspaces yet. Create one to get started.</p>
      ) : (
        <div style={styles.grid}>
          {workspaces.map(ws => (
            <div key={ws.id} style={styles.card}>
              <h3 style={styles.cardTitle}>{ws.name}</h3>
              {ws.description && <p style={styles.cardDesc}>{ws.description}</p>}
              <p style={styles.cardMeta}>
                Created {new Date(ws.createdAt).toLocaleDateString()}
              </p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

const styles: Record<string, React.CSSProperties> = {
  container:  { maxWidth: '1100px', margin: '0 auto', padding: '2rem' },
  header:     { display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '2rem' },
  title:      { margin: 0, fontSize: '1.75rem', fontWeight: 700 },
  userInfo:   { display: 'flex', gap: '1rem', alignItems: 'center' },
  email:      { fontSize: '0.875rem', color: '#718096' },
  signOutBtn: { padding: '6px 14px', border: '1px solid #e2e8f0', borderRadius: '6px', cursor: 'pointer', background: 'white' },
  grid:       { display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(240px, 1fr))', gap: '1rem' },
  card:       { padding: '1.25rem', border: '1px solid #e2e8f0', borderRadius: '8px', background: '#fff', boxShadow: '0 1px 3px rgba(0,0,0,0.08)' },
  cardTitle:  { margin: '0 0 8px', fontSize: '1rem', fontWeight: 600 },
  cardDesc:   { margin: '0 0 8px', fontSize: '0.875rem', color: '#718096' },
  cardMeta:   { margin: 0, fontSize: '0.75rem', color: '#a0aec0' },
  empty:      { color: '#718096', fontStyle: 'italic' },
  loading:    { color: '#718096' },
  error:      { color: '#e53e3e' },
  retryBtn:   { padding: '6px 14px', background: '#4f46e5', color: '#fff', border: 'none', borderRadius: '6px', cursor: 'pointer' },
};
