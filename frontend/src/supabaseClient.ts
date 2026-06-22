// src/supabaseClient.ts
// =============================================================================
// SUPABASE CLIENT SINGLETON
// =============================================================================
// This file creates and exports a single Supabase client instance shared
// across the entire React application. Importing from this file guarantees
// that only one WebSocket connection is open at a time (important for
// Supabase Realtime subscriptions).
//
// Environment variables are loaded from a .env file at build time by
// Vite. Variables must be prefixed with VITE_ to be included in the browser.
// =============================================================================

import { createClient, SupabaseClient } from '@supabase/supabase-js';

const supabaseUrl  = import.meta.env.VITE_SUPABASE_URL as string;
const supabaseAnon = import.meta.env.VITE_SUPABASE_ANON_KEY as string;

if (!supabaseUrl || !supabaseAnon) {
  throw new Error(
    'Missing VITE_SUPABASE_URL or VITE_SUPABASE_ANON_KEY in .env file. ' +
    'Copy .env.example to .env and fill in your Supabase project values.'
  );
}

/**
 * The singleton Supabase client.
 * Use this for authentication, direct PostgREST queries,
 * and Realtime subscriptions.
 */
export const supabase: SupabaseClient = createClient(supabaseUrl, supabaseAnon, {
  auth: {
    // Persist the session in localStorage so users stay signed in
    // across page refreshes.
    persistSession: true,
    // Automatically refresh the access token before it expires so
    // the user never receives a 401 during an active session.
    autoRefreshToken: true,
    // Detect session tokens in the URL hash after OAuth redirects.
    detectSessionInUrl: true,
  },
});
