// src/App.jsx
import React from 'react';
import { AuthProvider, useAuth } from './context/AuthContext.jsx';
import { LoginForm } from './components/auth/LoginForm.jsx';
import { WorkspaceList } from './components/workspace/WorkspaceList.jsx';

function AppInner() {
  const { session, loading } = useAuth();

  if (loading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: '100vh' }}>
        <p>Loading…</p>
      </div>
    );
  }

  // Route guard: show login if no active session
  if (!session) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', minHeight: '100vh', background: '#f7fafc' }}>
        <LoginForm />
      </div>
    );
  }

  return <WorkspaceList />;
}

export default function App() {
  return (
    <AuthProvider>
      <AppInner />
    </AuthProvider>
  );
}
