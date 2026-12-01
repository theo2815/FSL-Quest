// The gallery's sample state of SCR-16 (never imported by the app).
import type { CameraPermissionState } from './CameraPermissionScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-16',
			state: { header: { title: 's10.l1', part: 2 } } satisfies CameraPermissionState,
			leads: { onClose: 'scr-10a', onTurnOn: 'scr-18a', onSkip: 'scr-23' }
		}
	]
} as const;
