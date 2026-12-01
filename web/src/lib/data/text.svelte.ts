// The app's words, read straight from shared/text/ (one file per feature; a key lives in one file only).
// Rules both loaders follow: shared/rules/text-examples.json.
import account from '#shared/text/account.json';
import bao from '#shared/text/bao.json';
import certificate from '#shared/text/certificate.json';
import classes from '#shared/text/classes.json';
import common from '#shared/text/common.json';
import home from '#shared/text/home.json';
import onboarding from '#shared/text/onboarding.json';
import practice from '#shared/text/practice.json';
import progress from '#shared/text/progress.json';
import session from '#shared/text/session.json';
import settings from '#shared/text/settings.json';
import teach from '#shared/text/teach.json';

const lines = {
	...account,
	...bao,
	...certificate,
	...classes,
	...common,
	...home,
	...onboarding,
	...practice,
	...progress,
	...session,
	...settings,
	...teach
};

export type TextKey = keyof typeof lines;
export type Lang = 'en' | 'fil' | 'ceb';
export const LANGS: readonly Lang[] = ['en', 'fil', 'ceb'];
export type Slots = Record<string, string | number>;

// The one language setting. It changes only the written text, never the signs.
const setting = $state<{ lang: Lang }>({ lang: 'en' });

export const lang = (): Lang => setting.lang;
export function setLang(next: Lang) {
	setting.lang = next;
}

/** Each {slot} is replaced once, left to right; a value is never filled again. A missing slot stays visible. */
export function fill(line: string, slots: Slots = {}): string {
	return line.replace(/\{(\w+)\}/g, (slot, name: string) =>
		name in slots ? String(slots[name]) : slot
	);
}

/** The line of `key` in the current language, with its slots filled. */
export function t(key: TextKey, slots?: Slots): string {
	return fill(lines[key][setting.lang], slots);
}
