// The gallery's sample state of SCR-25 (never imported by the app). The badge is a sample.
import type { NewBadgeState } from './NewBadgeSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-25',
			state: { badge: { name: 'badge.first', rule: 'badge.first.rule' } } satisfies NewBadgeState,
			leads: { onOk: 'scr-24a' }
		}
	]
} as const;
