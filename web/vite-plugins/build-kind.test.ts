import { describe, expect, it } from 'vitest';
import { remoteConstants } from './build-kind.ts';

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
