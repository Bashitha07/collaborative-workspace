// src/context/AuthContext.tsx
// =============================================================================
// AUTH CONTEXT
// Wraps the entire app and exposes the current Supabase session + user object
// to any component via the useAuth() hook, eliminating prop-drilling.
// =============================================================================

import React, {
  createContext,
  useContext,
  useEffect,
  useState,
  ReactNode,
} from 'react';
import { Session, User, AuthError } from '@supabase/supabase-js';
import { supabase } from '../supabaseClient';

// =============================================================================
// CONTEXT SHAPE
// =============================================================================

interface AuthContextValue {
  /** The active Supabase session, or null if not signed in */
  session: Session | null;
  /** The authenticated user object extracted from the session */
  user: User | null;
  /** True while the initial session is being loaded from storage */
  loading: boolean;
  /** Sign in with email + password */
  signIn: (email: string, password: string) => Promise<{ error: AuthError | null }>;
  /** Register a new account */
  signUp: (email: string, password: string, displayName: string) => Promise<{ error: AuthError | null }>;
  /** Sign out and clear the local session */
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

// =============================================================================
// PROVIDER COMPONENT
// =============================================================================

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading]  = useState(true);

  useEffect(() => {
    // Load the persisted session on first mount.
    // If no session exists, session will be null and we stop loading.
    supabase.auth.getSession().then(({ data: { session } }) => {
      setSession(session);
      setLoading(false);
    });

    // Subscribe to auth state changes (sign-in, sign-out, token refresh).
    // This keeps our local state in sync with Supabase's internal state.
    const { data: { subscription } } = supabase.auth.onAuthStateChange(
      (_event, session) => {
        setSession(session);
        setLoading(false);
      }
    );

    // Cleanup: unsubscribe when the provider unmounts to prevent memory leaks
    return () => subscription.unsubscribe();
  }, []);

  const signIn = async (email: string, password: string) => {
    const { error } = await supabase.auth.signInWithPassword({ email, password });
    return { error };
  };

  const signUp = async (email: string, password: string, displayName: string) => {
    const { error } = await supabase.auth.signUp({
      email,
      password,
      options: {
        // This metadata is read by the handle_new_user() trigger
        // in the database to populate public.users.display_name
        data: { display_name: displayName },
      },
    });
    return { error };
  };

  const signOut = async () => {
    await supabase.auth.signOut();
  };

  const value: AuthContextValue = {
    session,
    user: session?.user ?? null,
    loading,
    signIn,
    signUp,
    signOut,
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}

// =============================================================================
// HOOK
// =============================================================================

/**
 * useAuth — consume the AuthContext from any component.
 * Throws if used outside of <AuthProvider>.
 */
export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an <AuthProvider>');
  }
  return ctx;
}
