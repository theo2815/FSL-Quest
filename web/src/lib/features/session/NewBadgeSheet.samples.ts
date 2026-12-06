// The gallery's sample state of SCR-25 (never imported by the app). The badge is a sample.
import { t } from '#lib/data/text.svelte.ts';
import type { NewBadgeState } from './NewBadgeSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-25',
			get state() {
				return { badges: [{ name: t('badge.first'), rule: t('badge.first.rule') }] } satisfies NewBadgeState;
			},
			leads: { onOk: 'scr-24a' }
		}
	]
} as const;
