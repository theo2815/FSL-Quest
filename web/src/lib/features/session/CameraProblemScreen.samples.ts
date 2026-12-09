// The gallery's sample states of SCR-17 (never imported by the app).
import type { CameraProblemState } from './CameraProblemScreen.state.ts';

const header = { title: 's10.l1', cameraOff: true } as const;
const leads = { onClose: 'scr-10a', onTryAgain: 'scr-16', onSkip: 'scr-23' } as const;
const exam = { title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left: 665, limit: 1200 }, cameraOff: true } as const;
const inExam = { onClose: 'scr-56h', onTryAgain: 'scr-56b', onSkip: 'scr-56g' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-17a', state: { header, problem: 'refused' } satisfies CameraProblemState, leads },
		{ mockup: 'scr-17b', state: { header, problem: 'missing' } satisfies CameraProblemState, leads },
		{ mockup: 'scr-17c', state: { header, problem: 'in-use' } satisfies CameraProblemState, leads },
		{ mockup: 'scr-17d', state: { header, problem: 'blocked' } satisfies CameraProblemState, leads: { ...leads, onTryAgain: null } },
		{ mockup: 'scr-17e', state: { header, problem: 'missing', phone: true } satisfies CameraProblemState, leads },
		// SCR-56: the same failures in an exam; the timer keeps running and the skip is saved as Skipped (camera).
		{ mockup: 'scr-56d', state: { header: exam, problem: 'refused' } satisfies CameraProblemState, leads: inExam },
		{ mockup: 'scr-56e', state: { header: exam, problem: 'missing' } satisfies CameraProblemState, leads: inExam }
	]
} as const;
