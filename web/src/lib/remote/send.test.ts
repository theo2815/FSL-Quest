import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { OutboxItem } from '#lib/data/store.ts';

// Thin pilot sender (S4-03; FR-122, NFR-39).
const list = vi.fn<() => Promise<OutboxItem[]>>();
const remove = vi.fn<(id: string) => Promise<void>>();
const rpc = vi.fn();
const getClient = vi.fn(() => Promise.resolve({ rpc }));

vi.mock('#lib/data/store.ts', () => ({
	store: { outbox: { list, remove } }
}));
vi.mock('./client.ts', () => ({ getClient }));

const row1: OutboxItem = {
	id: 'best:lesson-alphabet-1',
	kind: 'best',
	payload: { id: 'lesson-alphabet-1', kind: 'lesson', quiz: 5, stars: 3, points: 30, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-07T01:00:00.000Z', changedAt: '2026-12-07T01:00:00.000Z' },
	createdAt: '2026-12-07T01:00:00.000Z'
};
const row2: OutboxItem = {
	id: 'best:lesson-alphabet-2',
	kind: 'best',
	payload: { id: 'lesson-alphabet-2', kind: 'lesson', quiz: 4, stars: 2, points: 20, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-07T02:00:00.000Z', changedAt: '2026-12-07T02:00:00.000Z' },
	createdAt: '2026-12-07T02:00:00.000Z'
};

describe('remote sendOnce', () => {
	beforeEach(() => {
		list.mockReset();
		remove.mockReset().mockResolvedValue(undefined);
		rpc.mockReset();
		getClient.mockClear();
		vi.stubGlobal('__FSLQ_BUILD_NO__', 1);
	});

	it('send: an empty outbox gives empty and makes no client', async () => {
		list.mockResolvedValue([]);
		const { sendOnce } = await import('./send.ts');
		expect(await sendOnce()).toBe('empty');
		expect(getClient).not.toHaveBeenCalled();
		expect(remove).not.toHaveBeenCalled();
	});

	it('send: a server error gives failed and leaves the row', async () => {
		list.mockResolvedValue([row1]);
		rpc.mockResolvedValue({ data: null, error: { message: 'boom' } });
		const { sendOnce } = await import('./send.ts');
		expect(await sendOnce()).toBe('failed');
		expect(rpc).toHaveBeenCalledWith('sync_progress', { build: 1, items: [row1.payload] });
		expect(remove).not.toHaveBeenCalled();
	});

	it('send: a success removes the row and gives sent', async () => {
		list.mockResolvedValue([row1, row2]);
		rpc.mockResolvedValue({ data: { saved: 1 }, error: null });
		const { sendOnce } = await import('./send.ts');
		expect(await sendOnce()).toBe('sent');
		expect(rpc).toHaveBeenCalledWith('sync_progress', { build: 1, items: [row1.payload] });
		expect(remove).toHaveBeenCalledWith(row1.id);
	});
});
