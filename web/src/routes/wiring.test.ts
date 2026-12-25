import { afterEach, expect, it, vi } from 'vitest';

afterEach(() => {
	vi.unstubAllGlobals();
	vi.restoreAllMocks();
});

// The checker the pages are handed, in each kind of build. Node has no camera, so the step ends at once with no frame.
async function linesOf(kind: string): Promise<string[]> {
	vi.stubGlobal('__FSLQ_BUILD__', kind);
	vi.stubGlobal('window', new EventTarget());
	vi.resetModules();
	const lines: string[] = [];
	for (const how of ['log', 'info', 'debug', 'warn', 'error'] as const) vi.spyOn(console, how).mockImplementation((...said) => void lines.push(said.join(' ')));
	const { getDeps } = await import('./wiring.ts');
	const checker = getDeps().checker();
	await expect(checker.start()).rejects.toThrow();
	checker.stop();
	return lines;
}

it.each(['dev', 'study'])('fslq-stats: a %s build prints one line of numbers when the camera step ends', async (kind) => {
	expect(await linesOf(kind)).toEqual(['FSLQ-STATS ready_ms=-1 fps=0.0']);
});

it('fslq-stats: a normal build prints nothing', async () => {
	expect(await linesOf('normal')).toEqual([]);
});
