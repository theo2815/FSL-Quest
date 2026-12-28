import { describe, expect, it } from 'vitest';
import { addTry, EMPTY, loadCounts, reportText, rowOf, saveCounts, TEST_PAGE, type Counts, type TryDone } from './counts.ts';

// The counts of the Sign Check test page (sign-check-test-page): kept on this device, apart from the learner progress.
const FILE = 'version 3 (0123456789ab)';
const try_ = (asked: string, signed: string | null, why: TryDone['why'] = null, more: Partial<TryDone> = {}): TryDone => ({ asked, signed, why, file: FILE, frames: 31, ms: 1000, size: [640, 480], ...more });
const all = (...tries: TryDone[]): Counts => tries.reduce(addTry, EMPTY);

function memory(start: Record<string, string> = {}) {
	const kept = { ...start };
	return { kept, getItem: (k: string) => kept[k] ?? null, setItem: (k: string, v: string) => void (kept[k] = v) };
}

describe('sign-check-test counts', () => {
	it('sign-check-test: a letter keeps its matched tries and each reason of a miss', () => {
		const c = all(try_('sign-a', 'sign-a'), try_('sign-a', 'sign-a', 'too-dark'), try_('sign-a', 'sign-a', 'too-dark'), try_('sign-a', 'sign-a', 'slower'));
		expect(rowOf(c, 'sign-a', 'sign-a')).toEqual({ asked: 'sign-a', signed: 'sign-a', matched: 1, tries: 4, misses: { 'too-dark': 2, slower: 1 } });
	});

	it('sign-check-test: a try wrong on purpose is counted apart, by the pair of letters', () => {
		const c = all(try_('sign-u', 'sign-u'), try_('sign-u', 'sign-r'), try_('sign-u', 'sign-r', 'slower'), try_('sign-u', null, 'slower'));
		expect(rowOf(c, 'sign-u', 'sign-u')).toMatchObject({ matched: 1, tries: 1 });
		expect(rowOf(c, 'sign-u', 'sign-r')).toMatchObject({ matched: 1, tries: 2 });
		expect(rowOf(c, 'sign-u', null)).toMatchObject({ matched: 0, tries: 1 });
	});

	it('sign-check-test: adding a try leaves the counts before it as they were', () => {
		const before = all(try_('sign-a', 'sign-a'));
		addTry(before, try_('sign-a', 'sign-a', 'no-hand'));
		expect(rowOf(before, 'sign-a', 'sign-a')).toMatchObject({ tries: 1, misses: {} });
	});

	it('sign-check-test: the counts come back after a reload, and a stored text that is not ours reads as no counts', () => {
		const m = memory();
		const c = all(try_('sign-u', 'sign-r'), try_('sign-a', 'sign-a', 'no-hand'));
		saveCounts(c, m);
		expect(loadCounts(m)).toEqual(c);
		const row = c.rows[0];
		const broken = [
			'not json',
			'null',
			'[]',
			'{}',
			JSON.stringify({ ...c, rows: [{ ...row, tries: '3' }] }),
			JSON.stringify({ ...c, rows: [{ ...row, asked: 5 }] }),
			JSON.stringify({ ...c, rows: [{ ...row, misses: null }] }),
			JSON.stringify({ ...c, rows: [{ ...row, misses: { 'too-dark': 'x' } }] }),
			JSON.stringify({ ...c, rows: [{ ...row, misses: { seen: 1 } }] }),
			JSON.stringify({ ...c, rows: [{ ...row, matched: row.tries + 1 }] }),
			JSON.stringify({ ...c, rows: [{ ...row, asked: 'sign-a\nmore' }] }),
			JSON.stringify({ ...c, rows: [row, row] }),
			JSON.stringify({ ...c, files: 'x' }),
			JSON.stringify({ ...c, files: ['version 3\nmore'] }),
			JSON.stringify({ ...c, ms: -1 }),
			JSON.stringify({ ...c, frames: -1 }),
			JSON.stringify({ ...c, size: ['a', 'b'] })
		];
		for (const text of broken) expect(loadCounts(memory({ [TEST_PAGE]: text })), text).toEqual(EMPTY);
		// Anything beside the counts is dropped, so it is never written back.
		expect(loadCounts(memory({ [TEST_PAGE]: JSON.stringify({ ...c, name: 'x', rows: c.rows.map((r) => ({ ...r, name: 'x' })) }) }))).toEqual(c);
	});

	it('sign-check-test: a browser that keeps nothing still counts on the page', () => {
		const shut = { getItem: () => { throw new Error('shut'); }, setItem: () => { throw new Error('shut'); } };
		expect(loadCounts(shut)).toEqual(EMPTY);
		expect(() => saveCounts(EMPTY, shut)).not.toThrow();
	});
});

describe('sign-check-test report', () => {
	it('sign-check-test: the copied text has the counts, the reasons, the wrong pairs, the checker file, the speed and the size', () => {
		const c = all(
			try_('sign-a', 'sign-a'),
			try_('sign-a', 'sign-a', 'no-hand'),
			try_('sign-a', 'sign-a', 'slower'),
			try_('sign-b', 'sign-b'),
			try_('sign-u', 'sign-r'),
			try_('sign-u', 'sign-r', 'distance'),
			try_('sign-y', null, 'slower')
		);
		expect(reportText(c, ['sign-a', 'sign-b', 'sign-u', 'sign-y'], ['sign-a', 'sign-b', 'sign-e', 'sign-u', 'sign-y', 'sign-z'])).toBe(
			[
				'FSL QUEST, Sign Check test page',
				'Checker file: version 3 (0123456789ab)',
				'Camera: 30.0 frames a second, picture 640 by 480',
				'',
				'Correct tries (matched of tries)',
				'A: 1 of 3. Not matched: no hand 1, sign slower 1',
				'B: 1 of 1',
				'Not tried: U, Y',
				'No camera check yet: E, Z',
				'',
				'Wrong on purpose (accepted of tries)',
				'U asked, R signed: 1 of 2 accepted. Not matched: closer or farther 1',
				'Y asked, letter not picked: 0 of 1 accepted. Not matched: sign slower 1'
			].join('\n')
		);
	});

	it('sign-check-test: with no try the text says so and makes up no number', () => {
		expect(reportText(EMPTY, ['sign-a'], ['sign-a'])).toBe(
			['FSL QUEST, Sign Check test page', 'Checker file: no try yet', 'Camera: not measured', '', 'Correct tries (matched of tries)', 'Not tried: A', '', 'Wrong on purpose (accepted of tries)', 'No tries'].join('\n')
		);
	});

	it('sign-check-test: counts that span two checker files name both', () => {
		const c = all(try_('sign-a', 'sign-a'), try_('sign-a', 'sign-a', null, { file: 'version 4 (ba9876543210)' }), try_('sign-a', 'sign-a'));
		expect(reportText(c, ['sign-a'], ['sign-a'])).toContain('Checker file: version 3 (0123456789ab), then version 4 (ba9876543210)');
	});

	it('NFR-35 sign-check-test: the text ends with the browser, the steps and the last problem, so one copy shows where a phone failed', () => {
		const opening = { browser: 'Mozilla/5.0 (Linux; Android 10; K) Firefox/155.0', steps: ['0.0 s camera asked, permission prompt', '1.2 s camera did not open: NotReadableError x'], problem: 'in-use' as const };
		expect(reportText(EMPTY, ['sign-a'], ['sign-a'], opening)).toMatch(
			/\n\nLast problem: in-use\nSteps of the last opening:\n0\.0 s camera asked, permission prompt\n1\.2 s camera did not open: NotReadableError x\nBrowser: Mozilla\/5\.0 \(Linux; Android 10; K\) Firefox\/155\.0$/
		);
		expect(reportText(EMPTY, ['sign-a'], ['sign-a'], { ...opening, problem: null })).toContain('Last problem: none');
	});

	it('sign-check-test: the text holds no rate, no grade, no date and nothing about the person, and names the browser only beside an opening', () => {
		const text = reportText(all(try_('sign-a', 'sign-a'), try_('sign-a', 'sign-a', 'light')), ['sign-a'], ['sign-a']);
		expect(text).not.toMatch(/%|percent|score|grade|accuracy|\d{4}-\d{2}|Mozilla|Chrome|Android|Windows/i);
	});
});
