import { mkdirSync, mkdtempSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { listShared } from './shared-files.ts';

// A throw-away shared/ folder holding the given files.
function shared(...files: string[]): string {
	const root = mkdtempSync(join(tmpdir(), 'shared-files-'));
	for (const f of files) {
		mkdirSync(dirname(join(root, f)), { recursive: true });
		writeFileSync(join(root, f), 'x');
	}
	return root;
}

const targets = (root: string) => listShared(root).map((f) => f.to).sort();

describe('shared-files', () => {
	it('shared-files: lists a file under shared/media and shared/models', () => {
		const root = shared('media/sign-a/video.mp4', 'models/hands.task');
		expect(listShared(root)).toEqual(
			expect.arrayContaining([
				{ from: join(root, 'media/sign-a/video.mp4'), to: 'media/sign-a/video.mp4' },
				{ from: join(root, 'models/hands.task'), to: 'models/hands.task' }
			])
		);
		expect(targets(root)).toEqual(['media/sign-a/video.mp4', 'models/hands.task']);
	});

	it('shared-files: a recording file (.hc or under recordings/) stops the build', () => {
		expect(() => listShared(shared('media/x.hc'))).toThrow(/media\/x\.hc/);
		expect(() => listShared(shared('models/recordings/take.mp4'))).toThrow(/recordings/);
		expect(() => listShared(shared('media/X.HC'))).toThrow(/X\.HC/);
		expect(() => listShared(shared('media/Recordings/take.mp4'))).toThrow(/Recordings/);
	});

	it('shared-files: .gitkeep, README files and list.json are not carried', () => {
		const root = shared('media/.gitkeep', 'models/.gitkeep', 'media/README.md', 'models/README', 'media/list.json', 'media/a.mp4');
		expect(targets(root)).toEqual(['media/a.mp4']);
	});

	it('shared-files: a file outside shared/media and shared/models is not carried', () => {
		const root = shared('content/signs/sign-a.json', 'text/common.json', 'rules/numbers.json', 'mediax/a.mp4');
		expect(targets(root)).toEqual([]);
		// A link inside media could pull in any outside file, so it stops the build ('junction' needs no admin on Windows).
		const outside = shared('take.mp4');
		const linked = shared('media/a.mp4');
		symlinkSync(outside, join(linked, 'media/link'), 'junction');
		expect(() => listShared(linked)).toThrow(/link/);
	});
});
