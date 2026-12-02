// The gallery's sample states of SCR-84 (never imported by the app). The exam name is a sample. The exam results are
// U9b: a cancel leads nowhere yet.
import type { CancelExamState } from './CancelExamSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-84a', state: { title: 'Alphabet Check 1', offline: false } satisfies CancelExamState, leads: { onKeep: 'scr-83c', onCancelExam: null } },
		{ mockup: 'scr-84b', state: { title: 'Alphabet Check 1', offline: true } satisfies CancelExamState, leads: { onKeep: 'scr-83c', onCancelExam: null } }
	]
} as const;
