import { describe, expect, it } from 'vitest';
import type { HandFrame } from '#lib/signcheck/eyes.ts';
import type { HandPoint } from '#lib/signcheck/judge.ts';
import { CAMERA_CLAIMS, createRecorder, framesWithHand, LETTER_GROUPS, recordingFile, takeClaim, VIDEO_CLAIMS, type Recording } from './recorder.ts';

const points = (): HandPoint[] => Array.from({ length: 21 }, (_, i) => [i / 21, 0.5, 0] as HandPoint);
const frame = (t: number, hand = true): HandFrame => ({
	t,
	light: 0.5,
	hands: hand ? [{ side: 'right', points: points() }] : []
});
const signs = import.meta.glob<{ id: string; kind: string }>('../../../../../shared/content/signs/sign-*.json', { eager: true, import: 'default' });

describe('recorder', () => {
	it('FR-42 recorder: a take holds only hand-point frames, and the file has hands owner, sign, take, fps and frames', () => {
		const r = createRecorder('sign-a', 3, 1000, 'owner');
		r.add(frame(0));
		r.add(frame(500, false));
		const rec = r.finish();
		expect(rec).toEqual({
			version: 1,
			hands: 'owner',
			sign: 'sign-a',
			take: 3,
			fps: 2,
			frames: [frame(0), frame(500, false)]
		});
		expect(Object.keys(JSON.parse(recordingFile(rec).text) as Recording).sort()).toEqual(['fps', 'frames', 'hands', 'sign', 'take', 'version']);
	});

	it('FR-49 recorder: the file name is <sign>.<take>.hands.json', () => {
		const r = createRecorder('sign-j', 12, 1000, 'owner');
		r.add(frame(0));
		const rec = r.finish();
		expect(recordingFile(rec)).toEqual({
			name: 'sign-j.12.hands.json',
			text: JSON.stringify(rec)
		});
	});

	it('FR-49 recorder: fps is the frames a second between the first and the last time', () => {
		const r = createRecorder('sign-a', 1, 10_000, 'owner');
		for (let i = 0; i < 31; i++) r.add(frame(1000 + i * 33.3));
		expect(r.finish().fps).toBe(30);
		const one = createRecorder('sign-a', 1, 10_000, 'owner');
		one.add(frame(5));
		expect(one.finish().fps).toBe(0);
	});

	it('FR-49 recorder: add says it is done once the window is full', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		expect(r.add(frame(100))).toBe(false);
		expect(r.add(frame(3099))).toBe(false);
		expect(r.add(frame(3100))).toBe(true);
	});

	it('FR-42 recorder: a frame with an image, a video or any key beyond t, light, aspect and hands is refused', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		for (const key of ['image', 'bitmap', 'video', 'data']) {
			expect(() => r.add({ ...frame(0), [key]: 'x' })).toThrow(/^recorder:/);
			const hand = { side: 'right', points: points(), [key]: 'x' };
			expect(() => r.add({ t: 0, light: 0.5, hands: [hand] } as HandFrame)).toThrow(/^recorder:/);
		}
		expect(() => r.add({ t: 0, light: 0.5 } as HandFrame)).toThrow(/^recorder:/);
		expect(() => r.finish()).toThrow(/^recorder:/);
	});

	it('FR-42 recorder: a hand that does not have 21 points of 3 finite numbers is refused', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		const bad: unknown[] = [
			points().slice(1),
			[...points().slice(1), [0, 0]],
			[...points().slice(1), [0, 0, NaN]],
			[...points().slice(1), [0, 0, '1']]
		];
		for (const p of bad)
			expect(() =>
				r.add({
					t: 0,
					light: 0.5,
					hands: [{ side: 'right', points: p as HandPoint[] }]
				})
			).toThrow(/^recorder:/);
		expect(() =>
			r.add({
				t: 0,
				light: 0.5,
				hands: [{ side: 'up' as 'left', points: points() }]
			})
		).toThrow(/^recorder:/);
		expect(() => r.add({ t: 0, light: 0.5, hands: [0, 1, 2].map(() => ({ side: 'right' as const, points: points() })) })).toThrow(/^recorder:/);
		expect(() => r.add({ t: Infinity, light: 0.5, hands: [] })).toThrow(/^recorder:/);
	});

	it('FR-49 recorder: a frame keeps the picture aspect the worker gives it; an aspect not above 0 is refused', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		r.add({ ...frame(0), aspect: 4 / 3 });
		expect(r.finish().frames[0].aspect).toBe(4 / 3);
		for (const aspect of [0, -1, NaN, Infinity]) expect(() => r.add({ ...frame(0), aspect })).toThrow(/^recorder:/);
	});

	it('FR-42 recorder: light outside 0 to 1 is refused', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		for (const light of [-0.01, 1.01, NaN]) expect(() => r.add({ t: 0, light, hands: [] })).toThrow(/^recorder:/);
		expect(r.add({ t: 0, light: 0, hands: [] })).toBe(false);
		expect(r.add({ t: 1, light: 1, hands: [] })).toBe(false);
	});

	it('FR-49 recorder: finish with no frame is refused', () => {
		expect(() => createRecorder('sign-a', 1, 3000, 'owner').finish()).toThrow(/^recorder:/);
	});

	it('FR-49 recorder: framesWithHand counts the frames that hold a hand', () => {
		const r = createRecorder('sign-a', 1, 3000, 'owner');
		[frame(0), frame(10, false), frame(20), frame(30, false), frame(40)].forEach((f) => r.add(f));
		expect(framesWithHand(r.finish())).toBe(3);
	});

	it('FR-49 recorder: LETTER_GROUPS lists all 26 letters sign-a to sign-z grouped into Lessons 1 to 6 with moving letters J and Z marked', () => {
		const ids = (from: string, to: string) =>
			Array.from({ length: to.charCodeAt(0) - from.charCodeAt(0) + 1 }, (_, i) => `sign-${String.fromCharCode(from.charCodeAt(0) + i)}`);
		const ranges: [string, string][] = [
			['a', 'e'],
			['f', 'j'],
			['k', 'o'],
			['p', 't'],
			['u', 'w'],
			['x', 'z']
		];
		expect(LETTER_GROUPS.map((g) => g.lesson)).toEqual([1, 2, 3, 4, 5, 6]);
		expect(LETTER_GROUPS.map((g) => g.signs.map((s) => s.id))).toEqual(ranges.map(([a, b]) => ids(a, b)));
		const all = LETTER_GROUPS.flatMap((g) => g.signs);
		expect(all.filter((s) => s.moving).map((s) => s.id)).toEqual(['sign-j', 'sign-z']);
		// The marks agree with the content: a moving letter is the sign whose kind is moving-letter.
		const kinds = Object.fromEntries(Object.values(signs).map((s) => [s.id, s.kind]));
		for (const s of all) expect(kinds[s.id] === 'moving-letter').toBe(s.moving);
	});

	it('FR-49 recorder: a take from a video file says hands internet-temp', () => {
		const r = createRecorder('sign-b', 1, 3000, 'internet-temp');
		r.add(frame(0));
		const rec = r.finish();
		expect(rec.hands).toBe('internet-temp');
		expect(recordingFile(rec).name).toBe('sign-b.1.internet-temp.hands.json');
		expect((JSON.parse(recordingFile(rec).text) as Recording).hands).toBe('internet-temp');
		expect(() => createRecorder('sign-b', 1, 3000, 'someone' as 'owner')).toThrow(/^recorder:/);
	});

	it('SR-17 recorder (RG-2, F-443): the camera says owner and a video internet-temp unless the researcher picks another claim', () => {
		// Before RG-2 every camera take said owner, whoever stood in front of it.
		expect(CAMERA_CLAIMS).toEqual(['owner', 'volunteer']);
		expect(VIDEO_CLAIMS).toEqual(['internet-temp', 'os2c-drive']);
		// The claim a take gets: the pick when it belongs to that input, else the input's first claim.
		expect(takeClaim(false, null)).toBe('owner');
		expect(takeClaim(false, 'volunteer')).toBe('volunteer');
		expect(takeClaim(false, 'os2c-drive')).toBe('owner');
		expect(takeClaim(true, null)).toBe('internet-temp');
		expect(takeClaim(true, 'os2c-drive')).toBe('os2c-drive');
		for (const picked of ['owner', 'volunteer', 'os2c-kaggle'] as const) expect(takeClaim(true, picked)).toBe('internet-temp');
		expect(takeClaim(false, 'os2c-kaggle')).toBe('owner');
	});

	it('SR-17 recorder (RG-2): a volunteer or OS-2c take keeps its claim, and the claims of sign-a take 1 never share a file name', () => {
		const names = (['owner', 'volunteer', 'internet-temp', 'os2c-drive', 'os2c-kaggle'] as const).map((hands) => {
			const r = createRecorder('sign-a', 1, 3000, hands);
			r.add(frame(0));
			const rec = r.finish();
			expect((JSON.parse(recordingFile(rec).text) as Recording).hands).toBe(hands);
			return recordingFile(rec).name;
		});
		expect(names).toEqual([
			'sign-a.1.hands.json',
			'sign-a.1.volunteer.hands.json',
			'sign-a.1.internet-temp.hands.json',
			'sign-a.1.os2c-drive.hands.json',
			'sign-a.1.os2c-kaggle.hands.json'
		]);
	});
});
