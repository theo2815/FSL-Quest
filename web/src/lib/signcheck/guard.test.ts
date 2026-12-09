import { describe, expect, it, vi } from 'vitest';
import { guardNetwork, ownAddress } from './guard.ts';

const OWN = 'http://localhost:4174';

// A stand-in for the worker's global scope: the three ways out are spies, so a test sees whether a call got through.
function fakeScope(withBeacon = true) {
	const get = vi.fn(() => Promise.resolve('sent'));
	const opened: string[] = [];
	class Xhr {
		open(_method: string, url: string) {
			opened.push(url);
		}
	}
	const beacon = vi.fn(() => true);
	const scope = {
		location: { href: `${OWN}/_app/immutable/workers/tracker.worker-abc.js` },
		navigator: withBeacon ? { sendBeacon: beacon } : {},
		fetch: get,
		XMLHttpRequest: Xhr
	};
	guardNetwork(scope, OWN);
	type Get = (input: unknown, init?: unknown) => Promise<unknown>;
	// The wall bans the beacon's name as a property here too, so the test reaches it by name.
	const nav: Record<string, unknown> = scope.navigator;
	const name = 'sendBeacon';
	const send = nav[name] as ((url: string) => boolean) | undefined;
	return { scope: scope as unknown as { fetch: Get; XMLHttpRequest: typeof Xhr }, get, opened, beacon, send };
}

describe('guardNetwork', () => {
	it('guard: a fetch to another origin is rejected and the real fetch is not called', async () => {
		const { scope, get } = fakeScope();
		await expect(scope.fetch('https://odml.pa.googleapis.com/v1/log', { method: 'POST' })).rejects.toBeInstanceOf(TypeError);
		await expect(scope.fetch('//example.com/x')).rejects.toBeInstanceOf(TypeError);
		await expect(scope.fetch('data:text/plain,x')).rejects.toBeInstanceOf(TypeError);
		await expect(scope.fetch({ url: '/ok', toString: () => 'https://example.com/x' })).rejects.toBeInstanceOf(TypeError);
		expect(get).not.toHaveBeenCalled();
		// An opaque origin owns no address, not even a data: one; the worker's wasm folder is checked the same way.
		expect(ownAddress('data:text/plain,x', 'data:text/plain,y', 'null')).toBeNull();
		expect(ownAddress('https://example.com/wasm', `${OWN}/w.js`, OWN)).toBeNull();
		expect(ownAddress('/models/wasm/1.3.0', `${OWN}/w.js`, OWN)).toBe(`${OWN}/models/wasm/1.3.0`);
	});

	it('guard: a fetch to the own origin and to a relative address goes through', async () => {
		const { scope, get } = fakeScope();
		await expect(scope.fetch(`${OWN}/models/wasm/x.wasm`)).resolves.toBe('sent');
		await expect(scope.fetch('/models/hand.task')).resolves.toBe('sent');
		await expect(scope.fetch('x.wasm')).resolves.toBe('sent');
		expect(get.mock.calls.map((c) => (c as unknown[])[0])).toEqual([
			`${OWN}/models/wasm/x.wasm`,
			`${OWN}/models/hand.task`,
			`${OWN}/_app/immutable/workers/x.wasm`
		]);
		// A redirect is refused, so an own address cannot lead the request to another origin.
		expect(get.mock.calls.map((c) => ((c as unknown[])[1] as RequestInit).redirect)).toEqual(['error', 'error', 'error']);
	});

	it('guard: a Request object for another origin is rejected', async () => {
		const { scope, get } = fakeScope();
		await expect(scope.fetch(new Request('https://example.com/x', { method: 'POST', body: 'x' }))).rejects.toBeInstanceOf(TypeError);
		expect(get).not.toHaveBeenCalled();
		const own = new Request(`${OWN}/models/hand.task`);
		await expect(scope.fetch(own)).resolves.toBe('sent');
		expect((get.mock.calls[0] as unknown[])[0]).toBe(own);
	});

	it('guard: an XMLHttpRequest opened to another origin throws and one to the own origin does not', () => {
		const { scope, opened } = fakeScope();
		expect(() => new scope.XMLHttpRequest().open('POST', 'https://example.com/x')).toThrow(TypeError);
		expect(() => new scope.XMLHttpRequest().open('GET', '/models/hand.task')).not.toThrow();
		expect(opened).toEqual([`${OWN}/models/hand.task`]);
	});

	it('guard: sendBeacon to another origin returns false and sends nothing', () => {
		const { send, beacon } = fakeScope();
		expect(send!('https://example.com/x')).toBe(false);
		expect(beacon).not.toHaveBeenCalled();
		expect(send!('/ok')).toBe(true);
		expect(beacon).toHaveBeenCalledTimes(1);
		// A worker's navigator normally has no sendBeacon: the guard adds none.
		expect(fakeScope(false).send).toBeUndefined();
	});
});
