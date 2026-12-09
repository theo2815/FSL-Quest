// The gallery's sample states of SCR-20 (never imported by the app). The sign, the counts and the seconds are
// samples. Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list.
import { t } from '#lib/data/text.svelte.ts';
import { numbers } from '#lib/data/rules.ts';
import type { SigningState } from './SigningScreen.state.ts';

const base = () => ({
	header: { title: 's10.l1', part: 2 },
	count: { n: 1, total: 3 },
	sign: { id: 'sign-a', word: t('letter.a') },
	tries: { n: 1, total: 3 },
	camera: 'on',
	hold: { left: numbers.signCheck.tryWindowSeconds / 2, window: numbers.signCheck.tryWindowSeconds }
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
				return { ...base(), cantSee: 'no-hand' } satisfies SigningState;
			},
			leads
		},
		{
			mockup: 'scr-20c',
			get state() {
				return { ...base(), cantSee: 'partly-out' } satisfies SigningState;
			},
			leads
		},
		{
			mockup: 'scr-20d',
			get state() {
				return { ...base(), cantSee: 'too-dark' } satisfies SigningState;
			},
			leads
		},
		{
			mockup: 'scr-20e',
			get state() {
				return { ...base(), cantSee: 'too-far' } satisfies SigningState;
			},
			leads
		},
		{
			mockup: 'scr-20f',
			get state() {
				return { ...base(), camera: 'off' } satisfies SigningState;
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
