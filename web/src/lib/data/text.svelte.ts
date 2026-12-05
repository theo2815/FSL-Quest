// The app's words, read straight from shared/text/ (one file per feature; a key lives in one file only).
// Rules both loaders follow: shared/rules/text-examples.json.
import type { LangCode } from '#lib/core/ids.ts';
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
export type Lang = LangCode;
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

/** A date field's value (YYYY-MM-DD) in words, such as "Thu, Dec 10" (AF-16; owner, 2026-12-02); '' when there is
 *  none or it is not a real date. */
export function dateWords(value: string): string {
	const [y, m, d] = (/^(\d{4})-(\d{2})-(\d{2})$/.exec(value) ?? []).slice(1).map(Number);
	const at = Date.UTC(y, m - 1, d); // reads a year under 100 as 1900 + year, so those are refused below
	if (!(y >= 1000) || m < 1 || m > 12 || d < 1 || at >= Date.UTC(y, m, 1)) return '';
	const days = Math.floor(at / 86_400_000);
	const wd = ((days % 7) + 11) % 7; // 1 January 1970 was a Thursday (4); 0 is Sunday
	return t('date.words', { wd: t(`date.wd${wd}` as TextKey), m: t(`date.m${m}` as TextKey), d });
}

/** A shown time keeps its AM or PM on the same line: "9:00 AM" never breaks as "9:00 / AM" (AF-16). */
export const oneLine = (shown: string) => shown.replace(/(\d) (AM|PM)\b/g, '$1 $2');
