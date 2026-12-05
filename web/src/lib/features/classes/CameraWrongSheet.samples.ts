// The gallery's sample states of SCR-60 (never imported by the app). The exam and its item are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { CameraWrongState } from './CameraWrongSheet.state.ts';

const flag = () => ({ sign: { id: 'sign-a', word: t('letter.a') }, work: 'Alphabet Check 1', item: 4 }) as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-60a',
			get state() {
				return { ...flag(), saved: false } satisfies CameraWrongState;
			},
			leads: { onSend: 'scr-60b', onClose: 'scr-58a' }
		},
		{
			mockup: 'scr-60b',
			get state() {
				return { ...flag(), saved: true } satisfies CameraWrongState;
			},
			leads: { onSend: null, onClose: 'scr-58a' }
		}
	]
} as const;
