// The gallery's sample states of SCR-12 (never imported by the app). The lesson names, the signs and their meanings
// are samples until the lesson content exists. Each `state` is a getter, so the gallery's language switch reaches it.
import { t } from '#lib/data/text.svelte.ts';
import type { LearnState } from './LearnScreen.state.ts';

// A stand-in sign: each how-to line, the mistake and "also" hold the reviewer's placeholder (plan rule 8).
const lines = () => {
	const reviewer = t('reviewer.words');
	return { howTo: [reviewer, reviewer, reviewer] as const, mistake: reviewer };
};
const thankYou = () => ({
	id: 'sign-thank-you',
	word: t('s12b.word'),
	others: [t('s12b.other1'), t('s12b.other2')] as const,
	box: t('s12c.video'),
	...lines()
});
const lesson2 = { title: 's09b.next.name', part: 0 } as const;
const later = { onClose: 'scr-10b', onNext: 'scr-13a', onBack: 'scr-12a', onHalf: null, onPause: null } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-12a',
			get state() {
				return {
					header: { title: 's10.l1', part: 0 },
					count: { n: 1, total: 5 },
					sign: {
						id: 'sign-a',
						word: t('s12a.word'),
						others: [t('s12a.other1'), t('s12a.other2')],
						box: t('s12a.photo'),
						photo: true,
						...lines()
					},
					resumed: true
				} satisfies LearnState;
			},
			leads: { onClose: 'scr-10a', onNext: 'scr-12b', onBack: null, onHalf: null, onPause: null, onTryAgain: null }
		},
		{
			mockup: 'scr-12b',
			get state() {
				return {
					header: lesson2,
					count: { n: 2, total: 5 },
					sign: { ...thankYou(), box: t('s12b.video'), also: t('reviewer.words') },
					half: true,
					open: true
				} satisfies LearnState;
			},
			leads: { ...later, onTryAgain: null }
		},
		{
			mockup: 'scr-12c',
			get state() {
				return { header: lesson2, count: { n: 2, total: 5 }, sign: thankYou(), media: 'loading' } satisfies LearnState;
			},
			leads: { ...later, onTryAgain: null }
		},
		{
			mockup: 'scr-12d',
			get state() {
				return {
					header: { ...lesson2, offline: true },
					count: { n: 2, total: 5 },
					sign: thankYou(),
					media: 'missing'
				} satisfies LearnState;
			},
			leads: { ...later, onTryAgain: 'scr-12c' }
		}
	]
} as const;
