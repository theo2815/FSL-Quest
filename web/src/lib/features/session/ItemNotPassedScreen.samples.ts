// The gallery's sample states of SCR-30's "On to the next item" (never imported by the app). The sign and the counts are
// samples. SCR-56c is the same screen in an exam.
import { t } from '#lib/data/text.svelte.ts';
import type { ItemNotPassedState } from './ItemNotPassedScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-30b',
			get state() {
				return {
					header: { title: 'fq.name', run: 'final' },
					count: { n: 12, total: 20 },
					sign: { id: 'sign-k', word: t('letter.k') }
				} satisfies ItemNotPassedState;
			},
			leads: { onClose: 'scr-10b', onNext: 'scr-31a' }
		},
		{
			// SCR-56: an exam camera item not passed after 3 tries; the exam moves on (FR-101).
			mockup: 'scr-56c',
			get state() {
				return {
					header: { title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left: 620, limit: 1200 } },
					count: { n: 4, total: 10 },
					sign: { id: 'sign-a', word: t('letter.a') }
				} satisfies ItemNotPassedState;
			},
			leads: { onClose: 'scr-56h', onNext: 'scr-56g' }
		}
	]
} as const;
