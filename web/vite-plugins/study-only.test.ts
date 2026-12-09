import { afterEach, describe, expect, it } from 'vitest';
import type { ConfigEnv, Plugin } from 'vite';
import { studyOnlyPlugin } from './study-only.ts';

const STUB_ID = '\0study-only-stub';
const origBuild = process.env.FSLQ_BUILD;

afterEach(() => {
	if (origBuild === undefined) delete process.env.FSLQ_BUILD;
	else process.env.FSLQ_BUILD = origBuild;
});

function setup(build: string | undefined, mode = 'production', command: ConfigEnv['command'] = 'build') {
	if (build === undefined) delete process.env.FSLQ_BUILD;
	else process.env.FSLQ_BUILD = build;
	const plugin: Plugin = studyOnlyPlugin();
	const cfgHook = typeof plugin.config === 'function' ? plugin.config : plugin.config?.handler;
	const resolveHook = typeof plugin.resolveId === 'function' ? plugin.resolveId : plugin.resolveId?.handler;
	const loadHook = typeof plugin.load === 'function' ? plugin.load : plugin.load?.handler;
	const env: ConfigEnv = { command, mode };
	const configResult = cfgHook?.call({} as never, {}, env);
	return {
		plugin,
		configResult,
		resolveId: (source: string, importer?: string) =>
			resolveHook?.call({} as never, source, importer, { attributes: {}, isEntry: false }),
		load: (id: string) => loadHook?.call({} as never, id)
	};
}

describe('study-only vite plugin', () => {
	it('FR-129: a dev build stubs an import of the accuracy test folder', () => {
		const p = setup('dev');
		expect(p.plugin.enforce).toBe('pre');
		expect(p.configResult).toEqual({ build: { rollupOptions: { shimMissingExports: true } } });
		expect(p.resolveId('#lib/features/accuracytest/tally.ts')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/accuracytest')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/accuracytest/tally.ts?raw')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/home/../accuracytest/tally.ts')).toBe(STUB_ID);
	});

	it('FR-129: a normal build stubs an import of the recorder folder', () => {
		const p = setup('normal');
		expect(p.configResult).toEqual({ build: { rollupOptions: { shimMissingExports: true } } });
		expect(p.resolveId('#lib/features/recorder/recorder.ts')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/recorder')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/Recorder/recorder.ts')).toBe(STUB_ID);
		expect(p.resolveId('#lib/features/home/../recorder/recorder.ts')).toBe(STUB_ID);
		expect(p.resolveId('../../lib/features/recorder/recorder.ts', '/repo/web/src/routes/record/+page.svelte')).toBe(STUB_ID);
	});

	it('FR-129: a dev build stubs an import of the accuracy store', () => {
		const p = setup('dev');
		expect(p.resolveId('#lib/data/accuracy.ts')).toBe(STUB_ID);
		expect(p.resolveId('#lib/data/accuracy')).toBe(STUB_ID);
		expect(p.resolveId('#lib/data/Accuracy.ts')).toBe(STUB_ID);
		expect(p.resolveId('#lib/data/accuracy.ts?url')).toBe(STUB_ID);
		expect(p.resolveId('#lib/core/../data/accuracy.ts')).toBe(STUB_ID);
		expect(p.resolveId('./accuracy', '/repo/web/src/lib/data/store.ts')).toBe(STUB_ID);
		expect(p.resolveId('C:\\repo\\web\\src\\lib\\data\\accuracy.ts')).toBe(STUB_ID);
	});

	it('FR-129: a study build leaves all three alone', () => {
		const p = setup('study');
		expect(p.configResult).toBeUndefined();
		expect(p.resolveId('#lib/features/accuracytest/tally.ts')).toBeUndefined();
		expect(p.resolveId('#lib/features/recorder/recorder.ts')).toBeUndefined();
		expect(p.resolveId('#lib/data/accuracy.ts')).toBeUndefined();
		expect(p.load('/repo/web/src/lib/data/accuracy.ts')).toBeUndefined();
	});

	it('FR-129: an import outside the study files is never stubbed in any build', () => {
		const safe = [
			'#lib/features/session/lesson.holder.svelte.ts',
			'#lib/features/accuracytest-notes/x.ts',
			'#lib/data/accuracy-notes.ts',
			'#lib/data/store.ts'
		];
		for (const kind of ['dev', 'study', 'normal']) {
			const p = setup(kind);
			for (const src of safe) {
				expect(p.resolveId(src)).toBeUndefined();
			}
		}
	});

	it('FR-129: the stub is an empty component, so a page that renders it draws nothing', () => {
		const p = setup('dev');
		expect(p.load(STUB_ID)).toBe('export default function StudyOnlyStub() {}');
		expect(p.load('#lib/data/store.ts')).toBeUndefined();
		expect(() => p.load('/repo/web/src/lib/data/accuracy.ts')).toThrow(/^study-only:/);
		expect(() => p.load('C:\\repo\\web\\src\\lib\\features\\recorder\\RecorderScreen.svelte')).toThrow(/^study-only:/);
	});

	it('FR-129: a Vitest run keeps the study files so their own tests run; a build in test mode still stubs them', () => {
		const vitest = setup('dev', 'test', 'serve');
		expect(vitest.configResult).toBeUndefined();
		expect(vitest.resolveId('#lib/data/accuracy.ts')).toBeUndefined();
		expect(vitest.resolveId('#lib/features/accuracytest/tally.ts')).toBeUndefined();
		expect(vitest.load('/repo/web/src/lib/data/accuracy.ts')).toBeUndefined();
		const vitestFlag = process.env.VITEST;
		delete process.env.VITEST; // a dev server started with --mode test is not a Vitest run
		try {
			expect(setup('dev', 'test', 'serve').resolveId('#lib/data/accuracy.ts')).toBe(STUB_ID);
		} finally {
			process.env.VITEST = vitestFlag;
		}
		const built = setup('normal', 'test');
		expect(built.resolveId('#lib/data/accuracy.ts')).toBe(STUB_ID);
		expect(() => built.load('/repo/web/src/lib/data/accuracy.ts')).toThrow(/^study-only:/);
	});

	it('FR-129: a gallery build with FSLQ_BUILD=study lets the study files in', () => {
		const p = setup('study', 'gallery');
		expect(p.configResult).toBeUndefined();
		expect(p.resolveId('#lib/features/accuracytest/AccuracyTestScreen.samples.ts')).toBeUndefined();
		expect(p.resolveId('#lib/features/recorder/recorder.ts')).toBeUndefined();
		expect(p.load('/repo/web/src/lib/features/accuracytest/AccuracyTestScreen.samples.ts')).toBeUndefined();
	});

	it('FR-129: a gallery build with FSLQ_BUILD dev or unset stubs the study files', () => {
		for (const build of ['dev', undefined]) {
			const p = setup(build, 'gallery');
			expect(p.configResult).toEqual({ build: { rollupOptions: { shimMissingExports: true } } });
			expect(p.resolveId('#lib/features/accuracytest/AccuracyTestScreen.samples.ts')).toBe(STUB_ID);
			expect(p.resolveId('#lib/features/recorder/recorder.ts')).toBe(STUB_ID);
			expect(p.resolveId('#lib/data/accuracy.ts')).toBe(STUB_ID);
			expect(() => p.load('/repo/web/src/lib/features/accuracytest/AccuracyTestScreen.samples.ts')).toThrow(/^study-only:/);
		}
	});
});
