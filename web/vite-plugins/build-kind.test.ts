import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import type { Plugin } from 'vite';
import { describe, expect, it } from 'vitest';
import { buildKindPlugin, cameraPluginConfig, remoteConstants } from './build-kind.ts';

// Build-time remote constants and test-only login guards (S4-03; F-318, F-379, G-12).
describe('build-kind remoteConstants', () => {
	it('build kind: a dev build holds the local address and the key from the environment', () => {
		expect(remoteConstants('dev', { FSLQ_SUPABASE_KEY: 'local-pub-key' })).toEqual({
			url: 'http://127.0.0.1:54321',
			key: 'local-pub-key',
			buildNo: 1,
			testLogin: false
		});
		expect(remoteConstants('dev', { FSLQ_SUPABASE_URL: 'http://localhost:54321', FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_BUILD_NO: '4' })).toEqual({
			url: 'http://localhost:54321',
			key: 'local-pub-key',
			buildNo: 4,
			testLogin: false
		});
	});

	it('build kind: study and normal builds hold no address and no key', () => {
		const env = { FSLQ_SUPABASE_URL: 'http://127.0.0.1:54321', FSLQ_SUPABASE_KEY: 'local-pub-key' };
		expect(remoteConstants('study', env)).toEqual({ url: '', key: '', buildNo: 1, testLogin: false });
		expect(remoteConstants('normal', env)).toEqual({ url: '', key: '', buildNo: 1, testLogin: false });
	});

	it('build kind: FSLQ_TESTLOGIN=1 turns the test-only login on in a dev build with a key', () => {
		expect(remoteConstants('dev', { FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_TESTLOGIN: '1' })).toEqual({
			url: 'http://127.0.0.1:54321',
			key: 'local-pub-key',
			buildNo: 1,
			testLogin: true
		});
	});

	it('build kind: the test-only login is off when FSLQ_TESTLOGIN is not set', () => {
		expect(remoteConstants('dev', { FSLQ_SUPABASE_KEY: 'local-pub-key' }).testLogin).toBe(false);
		expect(remoteConstants('dev', {}).testLogin).toBe(false);
	});

	it('build kind: FSLQ_TESTLOGIN with any word but 1 stops the build', () => {
		expect(() => remoteConstants('dev', { FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_TESTLOGIN: 'true' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('dev', { FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_TESTLOGIN: '0' })).toThrow(/^build-kind:/);
	});

	it('build kind: the test-only login in a study or a normal build stops the build', () => {
		expect(() => remoteConstants('study', { FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_TESTLOGIN: '1' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('normal', { FSLQ_SUPABASE_KEY: 'local-pub-key', FSLQ_TESTLOGIN: '1' })).toThrow(/^build-kind:/);
	});

	it('build kind: the test-only login without a key stops the build', () => {
		expect(() => remoteConstants('dev', { FSLQ_TESTLOGIN: '1' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('dev', { FSLQ_SUPABASE_KEY: '   ', FSLQ_TESTLOGIN: '1' })).toThrow(/^build-kind:/);
	});

	it('build kind: a dev build with an address that is not 127.0.0.1 or localhost stops the build', () => {
		expect(() => remoteConstants('dev', { FSLQ_SUPABASE_URL: 'https://example.supabase.co' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('dev', { FSLQ_SUPABASE_URL: 'not-a-url' })).toThrow(/^build-kind:/);
	});

	it('build kind: a build number that is not a whole number of at least 1 stops the build', () => {
		expect(remoteConstants('dev', {}).buildNo).toBe(1);
		expect(() => remoteConstants('dev', { FSLQ_BUILD_NO: '0' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('dev', { FSLQ_BUILD_NO: '1.5' })).toThrow(/^build-kind:/);
		expect(() => remoteConstants('dev', { FSLQ_BUILD_NO: 'x' })).toThrow(/^build-kind:/);
	});
});

// Build-time camera stand-in and camera-list override guards (S3-09c; F-213, F-270, F-432, F-439).
describe('build-kind camera & override guards', () => {
	const callConfig = (plugin: Plugin, mode: string, command: 'serve' | 'build') => {
		const hook = typeof plugin.config === 'function' ? plugin.config : plugin.config?.handler;
		return hook?.call({} as never, {}, { mode, command });
	};
	const callLoad = (plugin: Plugin, id: string) => {
		const hook = typeof plugin.load === 'function' ? plugin.load : plugin.load?.handler;
		return hook?.call({} as never, id);
	};

	it('build kind: FSLQ_CAMERA_LIST stops a normal build unconditionally', () => {
		expect(() => cameraPluginConfig('normal', { FSLQ_CAMERA_LIST: 'tests/fixtures/camera-list.json' })).toThrow(
			'build-kind: FSLQ_CAMERA_LIST cannot be set in a normal build'
		);
		expect(() => cameraPluginConfig('normal', { FSLQ_CAMERA_LIST: '  tests/fixtures/camera-list.json  ' })).toThrow(
			'build-kind: FSLQ_CAMERA_LIST cannot be set in a normal build'
		);
	});

	it('build kind: FSLQ_CAMERA_LIST is accepted for dev and study builds', () => {
		expect(cameraPluginConfig('dev', { FSLQ_CAMERA_LIST: ' tests/fixtures/camera-list.json ' })).toEqual({
			checker: 'real',
			cameraList: 'tests/fixtures/camera-list.json'
		});
		expect(cameraPluginConfig('study', { FSLQ_CAMERA_LIST: 'tests/fixtures/camera-list.json' })).toEqual({
			checker: 'real',
			cameraList: 'tests/fixtures/camera-list.json'
		});
		expect(cameraPluginConfig('normal', { FSLQ_CAMERA_LIST: '   ' })).toEqual({
			checker: 'real',
			cameraList: undefined
		});
	});

	it('build kind: FSLQ_CHECKER refuses standin on normal and rejects unknown words', () => {
		expect(cameraPluginConfig('dev', {})).toEqual({ checker: 'real', cameraList: undefined });
		expect(cameraPluginConfig('dev', { FSLQ_CHECKER: 'standin' })).toEqual({ checker: 'standin', cameraList: undefined });
		expect(cameraPluginConfig('study', { FSLQ_CHECKER: 'standin' })).toEqual({ checker: 'standin', cameraList: undefined });
		expect(() => cameraPluginConfig('normal', { FSLQ_CHECKER: 'standin' })).toThrow(
			'build-kind: the stand-in checker cannot be built into a normal build'
		);
		expect(() => cameraPluginConfig('dev', { FSLQ_CHECKER: 'fake' })).toThrow(
			'build-kind: unknown FSLQ_CHECKER "fake": use real or standin'
		);
	});

	it('build kind: buildKindPlugin().load overrides shared/content/camera-list.json in dev and study for serve and build', async () => {
		const prevBuild = process.env.FSLQ_BUILD;
		const prevList = process.env.FSLQ_CAMERA_LIST;
		const prevChecker = process.env.FSLQ_CHECKER;
		try {
			process.env.FSLQ_CAMERA_LIST = 'tests/fixtures/camera-list.json';
			delete process.env.FSLQ_CHECKER;
			const targetId = 'C:\\repo\\shared\\content\\camera-list.json';

			for (const [kind, command] of [
				['dev', 'serve'],
				['dev', 'build'],
				['study', 'serve'],
				['study', 'build']
			] as const) {
				process.env.FSLQ_BUILD = kind;
				const plugin = buildKindPlugin();
				expect(plugin.enforce).toBe('pre');
				await callConfig(plugin, command === 'serve' ? 'development' : 'production', command);
				const loaded = await callLoad(plugin, targetId);
				expect(typeof loaded).toBe('string');
				expect(JSON.parse(loaded as string)).toEqual({ version: 1, signs: [{ sign: 'sign-a', state: 'draft' }] });
				expect(await callLoad(plugin, 'C:\\repo\\shared\\content\\signs\\sign-a.json')).toBeUndefined();
			}
		} finally {
			if (prevBuild === undefined) delete process.env.FSLQ_BUILD;
			else process.env.FSLQ_BUILD = prevBuild;
			if (prevList === undefined) delete process.env.FSLQ_CAMERA_LIST;
			else process.env.FSLQ_CAMERA_LIST = prevList;
			if (prevChecker === undefined) delete process.env.FSLQ_CHECKER;
			else process.env.FSLQ_CHECKER = prevChecker;
		}
	});

	it('build kind: FR-47 a dev or study build reads web/camera-list.json when FSLQ_CAMERA_LIST is unset; a normal or gallery build keeps the shared list', async () => {
		const prevBuild = process.env.FSLQ_BUILD;
		const prevList = process.env.FSLQ_CAMERA_LIST;
		try {
			delete process.env.FSLQ_CAMERA_LIST;
			const targetId = 'C:\\repo\\shared\\content\\camera-list.json';
			const website = JSON.parse(readFileSync(resolve(process.cwd(), 'camera-list.json'), 'utf-8')) as { signs: unknown[] };
			expect(website.signs.length).toBeGreaterThan(0);

			for (const [kind, mode, wanted] of [
				['dev', 'development', website],
				['dev', 'production', website],
				['study', 'production', website],
				['normal', 'production', undefined],
				['dev', 'gallery', undefined],
				['dev', 'test', undefined]
			] as const) {
				process.env.FSLQ_BUILD = kind;
				const plugin = buildKindPlugin();
				await callConfig(plugin, mode, mode === 'development' ? 'serve' : 'build');
				const loaded = await callLoad(plugin, targetId);
				expect(loaded === undefined ? undefined : JSON.parse(loaded as string), `${kind} build, mode ${mode}`).toEqual(wanted);
			}
			// And through the plugin: a normal build with the override set stops before it reads any list.
			process.env.FSLQ_BUILD = 'normal';
			process.env.FSLQ_CAMERA_LIST = 'camera-list.json';
			expect(() => callConfig(buildKindPlugin(), 'production', 'build')).toThrow('build-kind: FSLQ_CAMERA_LIST cannot be set in a normal build');
		} finally {
			if (prevBuild === undefined) delete process.env.FSLQ_BUILD;
			else process.env.FSLQ_BUILD = prevBuild;
			if (prevList === undefined) delete process.env.FSLQ_CAMERA_LIST;
			else process.env.FSLQ_CAMERA_LIST = prevList;
		}
	});
});
