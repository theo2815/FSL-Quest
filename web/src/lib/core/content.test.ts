import { describe, expect, it } from 'vitest';
import { cameraSigns, type CameraEntry, type Content } from './content.ts';

const content = (camera: CameraEntry[]): Content => ({
	version: 1,
	signs: new Map(),
	lessons: new Map(),
	topics: new Map(),
	cards: new Map(),
	camera
});

describe('cameraSigns', () => {
	it('cameraSigns: an empty camera list gives an empty set in dev, study and normal', () => {
		for (const kind of ['dev', 'study', 'normal'] as const) expect(cameraSigns(content([]), kind).size).toBe(0);
	});

	it('cameraSigns: a draft entry counts in dev and study, not in normal', () => {
		const c = content([{ sign: 'sign-a', state: 'draft' }]);
		expect([...cameraSigns(c, 'dev')]).toEqual(['sign-a']);
		expect([...cameraSigns(c, 'study')]).toEqual(['sign-a']);
		expect(cameraSigns(c, 'normal').size).toBe(0);
	});

	it('cameraSigns: a passed entry counts in all three builds', () => {
		const c = content([{ sign: 'sign-b', state: 'passed', test: { accuracy: 1 } }]);
		for (const kind of ['dev', 'study', 'normal'] as const) expect([...cameraSigns(c, kind)]).toEqual(['sign-b']);
	});
});
