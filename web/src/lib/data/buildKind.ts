// Which kind of build this is (S2-16, FR-21): dev, study or normal, picked by whoever runs the build (FSLQ_BUILD) and
// compiled in as a constant by vite-plugins/build-kind.ts, so nothing at run time can change it.
import type { BuildKind } from '#lib/core/content.ts';

declare const __FSLQ_BUILD__: string;

const KINDS: readonly BuildKind[] = ['dev', 'study', 'normal'];

/** The build's kind; the build plugin passes its environment word here, so both refuse the same unknown words. */
export function buildKind(word: string = __FSLQ_BUILD__): BuildKind {
	if (!(KINDS as readonly string[]).includes(word)) throw new Error(`unknown build kind "${word}": use dev, study or normal`);
	return word as BuildKind;
}

/** A dev or study build says what it is: stand-in content, signs not reviewed yet (F-036). */
export const previewLine = (k: BuildKind): boolean => k !== 'normal';

/** Only a normal build may be listed by search engines (F-057). */
export const indexable = (k: BuildKind): boolean => k === 'normal';
