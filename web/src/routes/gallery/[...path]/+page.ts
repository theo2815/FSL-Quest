import type { EntryGenerator } from './$types';

// Every gallery page is prerendered in the gallery build. Outside it there are none, and vite.config.ts lets this
// route go unseen; the import below is then dropped from the build (tools/no_samples.py proves it).
export const entries: EntryGenerator = async () => {
	if (import.meta.env.MODE !== 'gallery') return [];
	const { entries } = await import('../entries.ts');
	return [{ path: '' }, ...entries.map((entry) => ({ path: entry.path }))];
};
