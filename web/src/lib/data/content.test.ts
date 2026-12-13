import { describe, expect, it } from 'vitest';
import { emptyCameraList, oneSignCameraList } from '#lib/core/testkit.ts';
import signA from '#shared/content/signs/sign-a.json';
import { contentFrom, findLesson, findSign, howTo, loadContent, meaning } from './content.ts';

const LANGS = ['en', 'fil', 'ceb'] as const;
const c = loadContent('dev');

describe('content loader', () => {
	it('content: Lesson 1 and its signs load in a dev build', () => {
		const lesson = findLesson(c, 'lesson-alphabet-1');
		expect(lesson?.signs).toEqual(['sign-a', 'sign-b', 'sign-c', 'sign-d', 'sign-e']);
		for (const id of lesson?.signs ?? []) expect(findSign(c, id)?.id).toBe(id);
	});

	it('content: NFR-48 NFR-50 every sign has its meaning, three how-to lines and a mistake line in en, fil and ceb', () => {
		expect(c.signs.size).toBeGreaterThan(0);
		for (const s of c.signs.values())
			for (const lang of LANGS) {
				expect(meaning(s, lang)).not.toBe('');
				expect(howTo(s, lang).every((line) => line !== '')).toBe(true);
				expect(s.mistake[lang]).not.toBe('');
			}
	});

	it('content: findSign gives undefined for an ID that is no longer in the content', () => {
		expect(findSign(c, 'sign-retired')).toBeUndefined();
		expect(findLesson(c, 'lesson-retired')).toBeUndefined();
	});

	it('content: a content version the loader does not know is refused', () => {
		const files = { 'shared/content/camera-list.json': { version: 2, signs: [] } };
		expect(() => contentFrom(files, 'dev')).toThrow(/version 2/);
		expect(contentFrom({ 'shared/content/camera-list.json': { version: 1, signs: [] } }, 'dev').version).toBe(1);
	});

	it('content: F-270 the shared camera list stays empty until RG-7 switches letters on; unit tests read it, and the website list is tested in build-kind.test.ts', () => {
		expect(c.camera).toEqual([]);
	});

	it('content: a camera list of the fixtures comes through contentFrom unchanged in a dev build', () => {
		expect(contentFrom({ 'shared/content/camera-list.json': { version: 1, signs: [...emptyCameraList] } }, 'dev').camera).toEqual([]);
		expect(contentFrom({ 'shared/content/camera-list.json': { version: 1, signs: oneSignCameraList('sign-a') } }, 'dev').camera).toEqual(
			oneSignCameraList('sign-a')
		);
	});

	it('content: a draft entry shows in a dev and a study build and not in a normal build', () => {
		const files = { 'shared/content/camera-list.json': { version: 1, signs: oneSignCameraList('sign-a') } };
		expect(contentFrom(files, 'dev').camera).toHaveLength(1);
		expect(contentFrom(files, 'study').camera).toHaveLength(1);
		expect(contentFrom(files, 'normal').camera).toHaveLength(0);
	});

	it('content: howTo gives three lines in the asked language', () => {
		const a = findSign(c, 'sign-a');
		expect(a && howTo(a, 'fil')).toEqual(signA.howTo.map((line) => line.fil));
		expect(a && howTo(a, 'ceb')).toEqual(signA.howTo.map((line) => line.ceb));
	});

	it('content: NFR-49 a lesson names only signs that exist', () => {
		expect(c.lessons.size).toBeGreaterThan(0);
		for (const lesson of c.lessons.values()) for (const id of lesson.signs) expect(c.signs.has(id), id).toBe(true);
	});
});
