// src/components/auth/LoginForm.tsx
import React, { useState, FormEvent } from 'react';
import { useAuth } from '../../context/AuthContext';

interface LoginFormProps {
  onSuccess?: () => void;
}

/**
 * LoginForm — handles email/password sign-in via Supabase Auth.
 * On success, the AuthContext updates its session state, which causes
 * any route guards in the parent tree to redirect to the dashboard.
 */
export function LoginForm({ onSuccess }: LoginFormProps) {
  const { signIn } = useAuth();

  const [email, setEmail]       = useState('');
  const [password, setPassword] = useState('');
  const [error, setError]       = useState<string | null>(null);
  const [loading, setLoading]   = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    const { error: authError } = await signIn(email, password);

    if (authError) {
      setError(authError.message);
    } else {
      onSuccess?.();
    }

    setLoading(false);
  };

  return (
    <form onSubmit={handleSubmit} style={styles.form}>
      <h2 style={styles.heading}>Sign In</h2>

      {error && <p style={styles.error}>{error}</p>}

      <label style={styles.label}>
        Email
        <input
          type="email"
          value={email}
          onChange={e => setEmail(e.target.value)}
          required
          style={styles.input}
          placeholder="you@example.com"
        />
      </label>

      <label style={styles.label}>
        Password
        <input
          type="password"
          value={password}
          onChange={e => setPassword(e.target.value)}
          required
          style={styles.input}
          placeholder="••••••••"
        />
      </label>

      <button type="submit" disabled={loading} style={styles.button}>
        {loading ? 'Signing in…' : 'Sign In'}
      </button>
    </form>
  );
}

const styles: Record<string, React.CSSProperties> = {
  form: {
    display: 'flex', flexDirection: 'column', gap: '1rem',
    maxWidth: '360px', margin: '0 auto', padding: '2rem',
    border: '1px solid #e2e8f0', borderRadius: '8px',
    backgroundColor: '#fff',
  },
  heading: { margin: 0, fontSize: '1.5rem', fontWeight: 600 },
  label:   { display: 'flex', flexDirection: 'column', gap: '4px', fontSize: '0.875rem', fontWeight: 500 },
  input:   { padding: '8px 12px', border: '1px solid #cbd5e0', borderRadius: '6px', fontSize: '1rem' },
  button:  { padding: '10px', backgroundColor: '#4f46e5', color: '#fff', border: 'none', borderRadius: '6px', fontSize: '1rem', cursor: 'pointer' },
  error:   { color: '#e53e3e', fontSize: '0.875rem', margin: 0 },
};
