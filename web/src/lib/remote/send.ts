// Thin pilot sender (S4-03; FR-122, NFR-39).
import { store } from '#lib/data/store.ts';
import { getClient } from './client.ts';

declare const __FSLQ_BUILD_NO__: number;

// shortcut: one row per call, no retry, no timer; the sender, the limits and the answers to not_agreed, account_gone and build_too_old are later tasks
export async function sendOnce(): Promise<'sent' | 'empty' | 'failed'> {
	const rows = await store.outbox.list();
	if (!rows.length) return 'empty';
	const row = rows[0];
	try {
		const client = await getClient();
		const { error } = await client.rpc('sync_progress', { build: __FSLQ_BUILD_NO__, items: [row.payload] });
		if (error) return 'failed';
		await store.outbox.remove(row.id);
		return 'sent';
	} catch {
		return 'failed';
	}
}
