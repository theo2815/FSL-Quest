// The gallery's sample states of SCR-76 (never imported by the app). The name is a sample.
import type { RemoveStudentState } from './RemoveStudentSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-76a', state: { name: 'Jun Perez', offline: false } satisfies RemoveStudentState, leads: { onKeep: 'scr-75a', onRemove: 'scr-75a' } },
		{ mockup: 'scr-76b', state: { name: 'Jun Perez', offline: true } satisfies RemoveStudentState, leads: { onKeep: 'scr-75a', onRemove: null } }
	]
} as const;
