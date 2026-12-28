// The gallery's sample states of SCR-20 (never imported by the app). The sign and the counts are
// samples. Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list.
import { t } from '#lib/data/text.svelte.ts';
import { LiveStill, type LiveSay } from '#lib/signcheck/index.ts';
import type { SigningState } from './SigningScreen.state.ts';

const base = () => ({
	header: { title: 's10.l1', part: 2 },
	count: { n: 1, total: 3 },
	sign: { id: 'sign-a', word: t('letter.a') },
	tries: { n: 1, total: 3 },
	camera: 'on'
}) as const;
const leads = { onClose: 'scr-10a', onSkip: 'scr-23' } as const;

// The live states (LH-7, F-483): a still made-up hand (never a person's) and a cue, over a plain light or dark backdrop.
// Each entry keeps a literal `mockup:`, which the gallery checks and tools/states.py read; Object.assign keeps the
// getters, so the words follow the language.
const live = (look: Parameters<typeof LiveStill>[0], say: LiveSay | null, backdrop: 'light' | 'dark', nice?: true) => ({
	get state() {
		return { ...base(), ...(nice ? { nice } : {}) } satisfies SigningState;
	},
	get props() {
		return { feed: LiveStill(look), cue: { say, seen: look !== 'gone', corner: 'left' as const }, backdrop };
	},
	leads
});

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
		Object.assign(live('away', null, 'light'), { mockup: 'scr-20g' }),
		Object.assign(live('half', 'hold', 'light'), { mockup: 'scr-20h' }),
		Object.assign(live('full', 'hold', 'dark'), { mockup: 'scr-20i' }),
		Object.assign(live('gone', 'no-hand', 'dark'), { mockup: 'scr-20j' }),
		Object.assign(live('away', 'partly-out', 'light'), { mockup: 'scr-20k' }),
		Object.assign(live('away', 'too-dark', 'dark'), { mockup: 'scr-20l' }),
		Object.assign(live('away', 'too-far', 'light'), { mockup: 'scr-20m' }),
		// The "Nice!" moment (LH-8): the saved pass, before the passed screen; Skip and close then lead to SCR-21.
		Object.assign(live('away', null, 'light', true), { mockup: 'scr-20n', leads: { onClose: 'scr-21', onSkip: 'scr-21' } }),
		Object.assign(live('away', null, 'dark', true), { mockup: 'scr-20o', leads: { onClose: 'scr-21', onSkip: 'scr-21' } }),
		// A moving sign (SC-MOVE-1): a part of its move is made.
		Object.assign(live('moving', 'move', 'light'), { mockup: 'scr-20p' }),
		Object.assign(live('moving', 'move', 'dark'), { mockup: 'scr-20q' }),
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
