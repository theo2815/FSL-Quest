// The gallery's sample states of the row-button confirms (never imported by the app). The names and the items are samples.
import type { ConfirmState } from './ConfirmSheet.state.ts';

const item = { name: 'Jun Perez', item: 'Alphabet Check 1 · item 5 · Sign Check: C' };

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-79d', state: { kind: 'unpublish', name: 'Greetings' } satisfies ConfirmState, leads: { onKeep: 'scr-79b', onConfirm: 'scr-73b' } },
		{ mockup: 'scr-88e', state: { kind: 'excuse', ...item } satisfies ConfirmState, leads: { onKeep: 'scr-88b', onConfirm: 'scr-88b' } },
		{ mockup: 'scr-88f', state: { kind: 'redo', ...item } satisfies ConfirmState, leads: { onKeep: 'scr-88b', onConfirm: 'scr-88b' } }
	]
} as const;
