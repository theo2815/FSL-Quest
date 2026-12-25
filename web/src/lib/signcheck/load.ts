// The one file of signcheck that may fetch, and only the build's own hashed model files (S3-07b, F-437, F-243, F-255).
// It may also open the tracker worker, so eyes.ts never names Worker. The load time limit is the checker's (numbers.json).
import models from 'virtual:fslq-models';
import type { NetChecker, SignEntry } from './judge.ts';

export type CheckerFile = { version: 1 | 2; signs: Record<string, SignEntry> };
export type ModelBundle = { hand: Uint8Array; checker: CheckerFile | NetChecker; wasmDir: string };

// A plain GET with no body and no header; the bytes must hash to the 12 hex inside the address (<stem>.<hex>.<ext>).
async function loadFile(url: string): Promise<Uint8Array> {
	let response: Response;
	try {
		response = await fetch(url);
	} catch (e) {
		throw new Error(`${url}: ${e instanceof Error ? e.message : 'network error'}`, { cause: e });
	}
	if (response.status !== 200) throw new Error(`${url}: answered ${response.status}`);
	if ((response.headers.get('Content-Type') ?? '').toLowerCase().startsWith('text/html')) throw new Error(`${url}: answered a page`);
	const bytes = new Uint8Array(await response.arrayBuffer());
	const want = /\.([0-9a-f]{12})\.[^./]+$/.exec(url)?.[1];
	const hex = Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256', bytes)), (b) => b.toString(16).padStart(2, '0')).join('');
	if (!want || !hex.startsWith(want)) throw new Error(`${url}: the file does not match its address`);
	return bytes;
}

export async function loadModels(): Promise<ModelBundle> {
	const { checker, hand, wasmDir } = models;
	if (checker === '') throw new Error('checker');
	const [handBytes, checkerBytes] = await Promise.all([loadFile(hand), loadFile(checker)]);
	let parsed: ModelBundle['checker'];
	try {
		// A cast, not a check: the checker tests version and the sign's entry before the judge gets one (S3-18b).
		parsed = JSON.parse(new TextDecoder().decode(checkerBytes)) as ModelBundle['checker'];
	} catch {
		throw new Error(`${checker}: not JSON`);
	}
	return { hand: handBytes, checker: parsed, wasmDir };
}

/** Whether every file the check needs is already kept on the device by the service worker, so nothing is downloaded. */
export async function modelsSaved(): Promise<boolean> {
	const { checker, hand, wasmDir } = models;
	// The two engine files the module worker loads (tracker.worker.ts).
	const engine = ['js', 'wasm'].map((ext) => `${wasmDir}/vision_wasm_module_internal.${ext}`);
	try {
		return (await Promise.all([hand, checker, ...engine].map((url) => caches.match(url)))).every(Boolean);
	} catch {
		return false; // a browser that refuses its storage keeps nothing
	}
}

// The hand model alone, for the study build's recorder (S3-16): it needs no checker, which S3-17 builds from its takes.
export async function loadHand(): Promise<Pick<ModelBundle, 'hand' | 'wasmDir'>> {
	return { hand: await loadFile(models.hand), wasmDir: models.wasmDir };
}

export function openTrackerWorker(): Worker {
	return new Worker(new URL('./tracker.worker.ts', import.meta.url), { type: 'module' });
}
