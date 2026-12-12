// What the gallery shows, found by file name, so a later task only adds files (UB-05):
// - a ui piece: src/lib/ui/<Piece>.gallery.svelte, at /gallery/ui/<Piece>;
// - a screen sample: an item of `samples.list` in src/lib/features/<feature>/<Name>.samples.ts, shown with the
//   screen <Name>.svelte beside it, at /gallery/screen/<mockup state>;
// - the self-test fixtures: web/tests/fixtures/<Name>.gallery.svelte, at /gallery/fixture/<Name> (not listed).
import type { Component } from 'svelte';

/** One sample state of a screen. `leads` names every event of the screen: the mockup state it opens, or null. `props`
 * are the screen's other props, kept out of its state, such as a still live feed (LH-7). */
export type Sample = { mockup: string; state: unknown; leads?: Record<string, string | null>; props?: Record<string, unknown> };
type SampleFile = { samples: { marker: 'FSLQ-SAMPLE'; list: Sample[] } };
// eslint-disable-next-line @typescript-eslint/no-explicit-any -- a screen's own props are checked in its feature
type Any = Component<any>;

export type Entry = {
	path: string;
	kind: 'ui' | 'screen' | 'fixture';
	title: string;
	/** The screen ID (SCR-nn) of a screen sample. */
	screen?: string;
	sample?: Sample;
	load: () => Promise<Any>;
};

const pieces = import.meta.glob<Any>('/src/lib/ui/*.gallery.svelte', { import: 'default' });
const fixtures = import.meta.glob<Any>('/tests/fixtures/*.gallery.svelte', { import: 'default' });
const screens = import.meta.glob<Any>('/src/lib/features/**/*.svelte', { import: 'default' });
const sampleFiles = import.meta.glob<SampleFile>('/src/lib/features/**/*.samples.ts', { eager: true });

const name = (file: string) => file.replace(/^.*\/|\.gallery\.svelte$/g, '');
const missing = (file: string) => () => Promise.reject(new Error(`${file} has no screen beside it`));

export const entries: Entry[] = [
	...Object.entries(pieces).map(([file, load]): Entry => ({ path: `ui/${name(file)}`, kind: 'ui', title: name(file), load })),
	...Object.entries(sampleFiles).flatMap(([file, mod]) => {
		const screenFile = file.replace(/\.samples\.ts$/, '.svelte');
		// A study-only sample file is an empty stub outside a study gallery build (S3-20b), so it adds nothing.
		return (mod.samples?.list ?? []).map((sample): Entry => {
			const screen = sample.mockup.replace(/^scr-(\d+).*$/, 'SCR-$1');
			return {
				path: `screen/${sample.mockup}`,
				kind: 'screen',
				title: `${screen} ${sample.mockup}`,
				screen,
				sample,
				load: screens[screenFile] ?? missing(screenFile)
			};
		});
	}),
	...Object.entries(fixtures).map(([file, load]): Entry => ({ path: `fixture/${name(file)}`, kind: 'fixture', title: name(file), load }))
];
