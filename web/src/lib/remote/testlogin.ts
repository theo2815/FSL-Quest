// Test-only login hook for local and CI pilot runs (S4-03; F-379, G-12). Never compiled into builds without FSLQ_TESTLOGIN=1.
import { store } from '#lib/data/store.ts';
import { getClient } from './client.ts';
import { sendOnce } from './send.ts';

export const MARK = 'FSLQ-TESTLOGIN';

export async function testLogin(email: string, password: string): Promise<string> {
	const client = await getClient();
	const up = await client.auth.signUp({ email, password });
	if (up.error && !/already registered/i.test(up.error.message)) {
		throw new Error(`testLogin signUp failed: ${up.error.message}`);
	}
	const { data, error } = await client.auth.signInWithPassword({ email, password });
	if (error || !data.user) {
		throw new Error(`testLogin signInWithPassword failed: ${error?.message ?? 'no user'}`);
	}
	if (typeof sessionStorage !== 'undefined') sessionStorage.setItem(MARK, '1');
	store.outbox.record(true);
	return data.user.id;
}

export function install(win: Window): void {
	// Keep pilot recording active across full-page navigations (such as page.goto in openLesson).
	if (win.sessionStorage?.getItem(MARK) === '1') store.outbox.record(true);
	(win as unknown as { __fslq?: unknown }).__fslq = {
		mark: MARK,
		login: testLogin,
		send: sendOnce,
		pending: async () => (await store.outbox.list()).length,
		local: (id: string) => store.best.get(id)
	};
}
