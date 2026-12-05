// The gallery's sample states of SCR-14 (never imported by the app): a right pair, a chosen sign waiting for its
// letter, and a pair that does not match; then every pair settled, with Next. The signs and letters are samples until the lesson content exists.
import { t } from '#lib/data/text.svelte.ts';
import type { MatchState } from './MatchScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-14',
			get state() {
				return {
					header: { title: 's10.l1', part: 1 },
					count: { n: 4, total: 5 },
					signs: [
						{ id: 'sign-c', label: t('match.s1'), photo: true, mark: 'right' },
						{ id: 'sign-a', label: t('match.s2'), photo: true, chosen: true },
						{ id: 'sign-e', label: t('match.s3'), photo: true, mark: 'miss' }
					],
					meanings: [
						{ id: 'sign-c', label: t('letter.c'), mark: 'right' },
						{ id: 'sign-a', label: t('letter.a') },
						{ id: 'sign-e', label: t('letter.e'), mark: 'miss' }
					]
				} satisfies MatchState;
			},
			leads: { onClose: 'scr-10a', onPick: 'scr-14-settled', onNext: null }
		},
		{
			// Draft signs with no picture yet: each box names its sign as a stand-in (F-179).
			mockup: 'scr-14-standin',
			get state() {
				return {
					header: { title: 's10.l1', part: 1 },
					count: { n: 4, total: 5 },
					signs: [
						{ id: 'sign-c', label: t('s13.standin', { sign: 'letter C' }), photo: true },
						{ id: 'sign-a', label: t('s13.standin', { sign: 'letter A' }), photo: true },
						{ id: 'sign-e', label: t('s13.standin', { sign: 'letter E' }), photo: true }
					],
					meanings: [
						{ id: 'sign-c', label: t('letter.c') },
						{ id: 'sign-a', label: t('letter.a') },
						{ id: 'sign-e', label: t('letter.e') }
					]
				} satisfies MatchState;
			},
			leads: { onClose: 'scr-10a', onPick: 'scr-14', onNext: null }
		},
		{
			mockup: 'scr-14-settled',
			get state() {
				return {
					header: { title: 's10.l1', part: 1 },
					count: { n: 4, total: 5 },
					signs: [
						{ id: 'sign-c', label: t('match.s1'), photo: true, mark: 'right' },
						{ id: 'sign-a', label: t('match.s2'), photo: true, mark: 'right' },
						{ id: 'sign-e', label: t('match.s3'), photo: true, mark: 'right' }
					],
					meanings: [
						{ id: 'sign-c', label: t('letter.c'), mark: 'right' },
						{ id: 'sign-a', label: t('letter.a'), mark: 'right' },
						{ id: 'sign-e', label: t('letter.e'), mark: 'right' }
					]
				} satisfies MatchState;
			},
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-15b' }
		}
	]
} as const;
