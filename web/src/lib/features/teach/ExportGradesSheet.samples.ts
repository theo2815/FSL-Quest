// The gallery's sample states of SCR-92 (never imported by the app). It is opened from the class page or the class
// progress; a download goes back to the class progress.
import type { ExportGradesState } from './ExportGradesSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-92a', state: { status: 'ready', file: 'Grade 9 FSL Club grades.xlsx' } satisfies ExportGradesState, leads: { onDownload: 'scr-87a', onCancel: 'scr-73b' } },
		{ mockup: 'scr-92b', state: { status: 'no-students' } satisfies ExportGradesState, leads: { onDownload: null, onCancel: 'scr-75b' } },
		{ mockup: 'scr-92c', state: { status: 'offline' } satisfies ExportGradesState, leads: { onDownload: null, onCancel: 'scr-73c' } }
	]
} as const;
