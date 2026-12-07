import { beforeEach, describe, expect, it, vi } from 'vitest';

// Lazy Supabase client (S4-03; F-303, F-304, F-318, G-06, G-17).
let loads = 0;
const createClient = vi.fn(() => ({ fake: true }));

vi.mock('@supabase/supabase-js', () => {
	loads++;
	return { createClient };
});

describe('remote client', () => {
	beforeEach(() => {
		loads = 0;
		createClient.mockClear();
		vi.resetModules();
	});

	it('client: importing the file does not load supabase-js', async () => {
		await import('./client.ts');
		expect(loads).toBe(0);
		expect(createClient).not.toHaveBeenCalled();
	});

	it('client: makeClient passes the address, the key and the pkce flow to createClient', async () => {
		const { makeClient } = await import('./client.ts');
		const client = await makeClient('http://127.0.0.1:54321', 'local-pub-key');
		expect(loads).toBe(1);
		expect(createClient).toHaveBeenCalledTimes(1);
		expect(createClient).toHaveBeenCalledWith('http://127.0.0.1:54321', 'local-pub-key', { auth: { flowType: 'pkce' } });
		expect(client).toEqual({ fake: true });
	});

	it('client: makeClient with no address or no key throws and loads nothing', async () => {
		const { makeClient } = await import('./client.ts');
		await expect(makeClient('', 'local-pub-key')).rejects.toThrow('no project address in this build');
		await expect(makeClient('http://127.0.0.1:54321', '')).rejects.toThrow('no project address in this build');
		expect(loads).toBe(0);
		expect(createClient).not.toHaveBeenCalled();
	});
});
