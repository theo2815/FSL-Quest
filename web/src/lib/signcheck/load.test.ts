import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

// The two files and their addresses: each address carries the first 12 hex of its file's sha256, as the build names it.
const files = vi.hoisted(() => {
	const hand = new Uint8Array([1, 2, 3, 4, 5]);
	const checker = new TextEncoder().encode(JSON.stringify({ version: 1, signs: {} }));
	const models = {
		checker: '/models/checker.e09269c011cb.json',
		hand: '/models/hand_landmarker.74f81fe167d9.task',
		wasmDir: '/models/wasm/1.2.3'
	};
	return { hand, checker, models, first: { ...models } };
});
vi.mock('virtual:fslq-models', () => ({ default: files.models }));

import { loadHand, loadModels, modelsSaved } from './load.ts';

type Answer = { status?: number; type?: string; body?: Uint8Array<ArrayBuffer> } | 'network';
let answers: Record<string, Answer>;
const get = vi.fn<(url: string, init?: RequestInit) => Promise<Response>>();

function answer(url: string) {
	const a = answers[url] ?? { status: 404 };
	if (a === 'network') return Promise.reject(new TypeError('Failed to fetch'));
	const body = a.body ?? new Uint8Array();
	return Promise.resolve(
		new Response(a.status === 404 ? null : body, { status: a.status ?? 200, headers: { 'Content-Type': a.type ?? 'application/octet-stream' } })
	);
}

beforeEach(() => {
	Object.assign(files.models, files.first);
	answers = {
		[files.models.hand]: { body: files.hand },
		[files.models.checker]: { body: files.checker, type: 'application/json' }
	};
	get.mockReset().mockImplementation((url) => answer(url));
	vi.stubGlobal('fetch', get);
});

afterEach(() => {
	vi.unstubAllGlobals();
});

describe('loadModels', () => {
	it('FR-45 loadModels: asks for the hand model and the checker file by the hashed addresses of the build', async () => {
		const bundle = await loadModels();
		expect(get.mock.calls.map((c) => c[0]).sort()).toEqual([files.models.checker, files.models.hand].sort());
		expect([...bundle.hand]).toEqual([...files.hand]);
		expect(bundle.checker).toEqual({ version: 1, signs: {} });
		expect(bundle.wasmDir).toBe('/models/wasm/1.2.3');
	});

	it('FR-45 loadModels: a file whose sha256 does not start with the hash in its address is refused', async () => {
		answers[files.models.hand] = { body: new Uint8Array([9, 9, 9]) };
		await expect(loadModels()).rejects.toThrow(/hand_landmarker/);
	});

	it('FR-45 loadModels: a 404 or a network error rejects with an Error that names the file', async () => {
		answers[files.models.checker] = { status: 404 };
		await expect(loadModels()).rejects.toThrow(/checker\./);
		answers[files.models.checker] = { body: files.checker, type: 'application/json' };
		answers[files.models.hand] = 'network';
		const error = await loadModels().catch((e: unknown) => e);
		expect(error).toBeInstanceOf(Error);
		expect((error as Error).message).toMatch(/hand_landmarker/);
	});

	it('FR-45 loadModels: an HTML answer is refused', async () => {
		answers[files.models.hand] = { body: files.hand, type: 'text/html; charset=utf-8' };
		await expect(loadModels()).rejects.toThrow(/hand_landmarker/);
	});

	it('FR-45 loadModels: with no checker address it rejects', async () => {
		files.models.checker = '';
		await expect(loadModels()).rejects.toThrow('checker');
		expect(get).not.toHaveBeenCalled();
	});

	it('FR-42 loadModels: every request is a plain GET with no body', async () => {
		await loadModels();
		expect(get).toHaveBeenCalledTimes(2);
		for (const [, init] of get.mock.calls) {
			expect(init?.method ?? 'GET').toBe('GET');
			expect(init?.body).toBeUndefined();
			expect(init?.headers).toBeUndefined();
		}
	});
});

describe('modelsSaved', () => {
	const device = (...urls: string[]) => vi.stubGlobal('caches', { match: (url: string) => Promise.resolve(urls.includes(url) ? new Response() : undefined) });
	const { hand, checker, wasmDir } = files.first;
	const js = `${wasmDir}/vision_wasm_module_internal.js`;
	const wasm = `${wasmDir}/vision_wasm_module_internal.wasm`;

	it('FR-45 modelsSaved: true only when every file the check needs is on the device', async () => {
		device(hand, checker, js, wasm);
		expect(await modelsSaved()).toBe(true);
		for (const gone of [hand, checker, js, wasm]) {
			device(...[hand, checker, js, wasm].filter((u) => u !== gone));
			expect(await modelsSaved(), gone).toBe(false);
		}
		expect(get).not.toHaveBeenCalled();
	});

	it('FR-45 modelsSaved: a browser that refuses its storage has nothing saved', async () => {
		vi.stubGlobal('caches', { match: () => Promise.reject(new Error('refused')) });
		expect(await modelsSaved()).toBe(false);
		vi.stubGlobal('caches', undefined);
		expect(await modelsSaved()).toBe(false);
	});
});

describe('loadHand', () => {
	it('FR-49 loadHand: loads the hand model by its hashed address with no checker address, and checks its hash', async () => {
		files.models.checker = '';
		const bundle = await loadHand();
		expect(get.mock.calls.map((c) => c[0])).toEqual([files.models.hand]);
		expect(bundle).toEqual({ hand: files.hand, wasmDir: '/models/wasm/1.2.3' });
		answers[files.models.hand] = { body: new Uint8Array([9, 9, 9]) };
		await expect(loadHand()).rejects.toThrow(/hand_landmarker/);
	});
});
