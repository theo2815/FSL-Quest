// Lazy Supabase client (S4-03; F-303, F-304, F-318, G-06, G-17). Only loaded after Log in or Sign up; never for a guest.
import type { SupabaseClient } from '@supabase/supabase-js';

declare const __FSLQ_SUPABASE_URL__: string;
declare const __FSLQ_SUPABASE_KEY__: string;

export type Client = SupabaseClient;

// shortcut: the library's default session storage and refresh timer; the lazy start-up with no timer before a session is a later task
export async function makeClient(url: string, key: string): Promise<Client> {
	if (!url || !key) throw new Error('no project address in this build');
	const { createClient } = await import('@supabase/supabase-js');
	return createClient(url, key, { auth: { flowType: 'pkce' } });
}

let cached: Promise<Client> | undefined;

/** Returns the one Supabase client for this page, loading the library on first call only. */
export function getClient(): Promise<Client> {
	return (cached ??= makeClient(__FSLQ_SUPABASE_URL__, __FSLQ_SUPABASE_KEY__));
}
