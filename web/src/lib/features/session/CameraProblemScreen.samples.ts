// The gallery's sample states of SCR-17 (never imported by the app).
import type { CameraProblemState } from './CameraProblemScreen.state.ts';

const header = { title: 's10.l1', cameraOff: true } as const;
const leads = { onClose: 'scr-10a', onTryAgain: 'scr-16', onSkip: 'scr-23' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-17a', state: { header, problem: 'refused' } satisfies CameraProblemState, leads },
		{ mockup: 'scr-17b', state: { header, problem: 'missing' } satisfies CameraProblemState, leads }
	]
} as const;
