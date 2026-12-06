// The gallery's sample states of SCR-31 (never imported by the app). The counts, points and badge are samples.
// "Review my mistakes" leads to Practice (SCR-36), which UB-40 builds.
import { t } from '#lib/data/text.svelte.ts';
import type { FinalQuestResultState } from './FinalQuestResultScreen.state.ts';

const header = { title: 'fq.name', run: 'final' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-31a',
			// A guest, as every S2 learner is: two badges at once (F-022) and the certificate needs an account (FR-63).
			get state() {
				return {
					header,
					passed: true,
					items: { n: 18, total: 20 },
					need: 16,
					points: 200,
					badges: [
						{ name: t('badge.alpha'), rule: t('badge.alpha.rule') },
						{ name: t('badge.quest'), rule: t('badge.quest.rule') }
					],
					guest: true
				} satisfies FinalQuestResultState;
			},
			leads: { onClose: 'scr-10b', onCertificate: 'scr-33a', onTryAgain: null, onReview: null, onMap: null }
		},
		{
			mockup: 'scr-31b',
			state: { header, passed: false, items: { n: 14, total: 20 }, need: 16, skipped: 2 } satisfies FinalQuestResultState,
			leads: { onClose: 'scr-10b', onCertificate: null, onTryAgain: 'scr-29a', onReview: null, onMap: 'scr-10b' }
		}
	]
} as const;
