// The gallery's sample states of SCR-18 (never imported by the app). Ready, the app moves on to SCR-19 by itself;
// the gallery has no event for that, so scr-19 is opened from the list.
import type { CheckerLoadingState } from './CheckerLoadingScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-18a',
			state: { header: { title: 's10.l1', part: 2 } } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: null, onSkip: 'scr-23' }
		},
		{
			mockup: 'scr-18b',
			state: { header: { title: 's10.l1', cameraOff: true }, failed: 'load' } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: 'scr-18a', onSkip: 'scr-23' }
		},
		{
			mockup: 'scr-18c',
			state: { header: { title: 's10.l1', cameraOff: true }, failed: 'too-old' } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: null, onSkip: 'scr-23' }
		},
		{
			mockup: 'scr-18d',
			state: { header: { title: 's10.l1', cameraOff: true }, failed: 'stopped' } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: 'scr-18a', onSkip: 'scr-23' }
		},
		{
			// The first download of the sign check (first-download-wait-web); website only, Android downloads nothing.
			mockup: 'scr-18e',
			state: { header: { title: 's10.l1', part: 2 }, downloading: true } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: null, onSkip: 'scr-23' }
		},
		{
			// SCR-56: the sign check is not working in an exam; skipping is the main way on (FR-45, FR-99).
			mockup: 'scr-56f',
			state: { header: { title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left: 665, limit: 1200 }, cameraOff: true }, failed: 'load' } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-56h', onTryAgain: 'scr-56b', onSkip: 'scr-56g' }
		}
	]
} as const;
