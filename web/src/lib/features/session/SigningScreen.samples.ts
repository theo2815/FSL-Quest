// The gallery's sample states of SCR-20 (never imported by the app). The sign, the counts and the seconds are
// samples. Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list.
import { t } from '#lib/data/text.svelte.ts';
import type { SigningState } from './SigningScreen.state.ts';

const base = () => ({
	header: { title: 's10.l1', part: 2 },
	count: { n: 1, total: 3 },
	sign: { id: 'sign-a', word: t('letter.a') },
	tries: { n: 1, total: 3 },
	hold: { left: 2, window: 3 }
}) as const;
const leads = { onClose: 'scr-10a', onSkip: 'scr-23' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-20a',
			get state() {
				return base() satisfies SigningState;
			},
			leads
		},
		{
			mockup: 'scr-20b',
			get state() {
				return { ...base(), noHands: true } satisfies SigningState;
			},
			leads
		},
		{
			// SCR-27: A is passed, B is checked now, C waits (FR-34).
			mockup: 'scr-27c',
			get state() {
				return {
					...base(),
					header: { title: 's10.challenge', run: 'challenge' },
					count: { n: 4, total: 10 },
					sign: { id: 'sign-b', word: t('letter.b') },
					row: [
						{ id: 'sign-a', sign: t('letter.a'), mark: 'passed' },
						{ id: 'sign-b', sign: t('letter.b'), mark: 'now' },
						{ id: 'sign-c', sign: t('letter.c'), mark: 'up-next' }
					]
				} satisfies SigningState;
			},
			leads: { onClose: 'scr-10b', onSkip: 'scr-28b' }
		}
	]
} as const;
