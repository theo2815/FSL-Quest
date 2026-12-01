// What Home and the quest map share: the marks of FR-24, the top bar's chips and the main tabs, with Home as this page.
import { t } from '#lib/data/text.svelte.ts';
import type { Mark } from '#lib/ui/mark.ts';
import type { Tab } from '#lib/ui/NavTabs.svelte';
import type { ChipStatus } from '#lib/ui/StatusChip.svelte';
import type { Backup, HomeEvents } from './HomeScreen.state.ts';

const MARKS = {
	locked: { icon: 'lock', key: 'mark.locked', tone: 'locked' },
	'not-started': { icon: 'circle', key: 'mark.notstarted', tone: 'plain' },
	'in-progress': { icon: 'circle-dot', key: 'mark.inprogress', tone: 'plain' },
	completed: { icon: 'circle-check', key: 'mark.completed', tone: 'right' },
	mastered: { icon: 'star', key: 'mark.mastered', tone: 'right' }
} as const;

/** The 5 marks of FR-24, as PathStop names them; named here too because ESLint cannot read a type out of a .svelte file. */
export type Status = keyof typeof MARKS;

/** A course's or a step's mark: its icon and its words (FR-24, NFR-26). */
export function mark(status: Status): Mark {
	const m = MARKS[status];
	return { icon: m.icon, tone: m.tone, status, text: t(m.key) };
}

const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup', waiting: 'chip.waiting' } as const;

/** The offline chip on every main screen (SCR-40, FR-125), then the backup chip (SCR-41, FR-126). */
export function chips(offline: boolean, backup: Backup): { status: ChipStatus; text: string }[] {
	return [
		...(offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
		{ status: backup, text: t(BACKUP[backup]) }
	];
}

export function tabs(on: Pick<HomeEvents, 'onPractice' | 'onProgress' | 'onSettings'>): Tab[] {
	return [
		{ label: t('nav.home'), icon: 'house', current: true },
		{ label: t('nav.practice'), icon: 'rotate-ccw', onselect: on.onPractice },
		{ label: t('nav.progress'), icon: 'trophy', onselect: on.onProgress },
		{ label: t('nav.settings'), icon: 'settings', onselect: on.onSettings }
	];
}
