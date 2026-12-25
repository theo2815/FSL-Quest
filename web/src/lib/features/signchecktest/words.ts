// The page's own words. They live here, not in shared/text, because every word there is in every build of both apps, and
// a normal build must hold none of these. tools/verify.py checks them like the shared ones.
import { fill, lang, type Slots } from '#lib/data/text.svelte.ts';
import words from './text/signchecktest.json';

export const w = (key: keyof typeof words, slots?: Slots): string => fill(words[key][lang()], slots);
