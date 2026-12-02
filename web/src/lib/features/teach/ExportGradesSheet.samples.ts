// The gallery's sample states of SCR-92 (never imported by the app). It is opened from the class page; the class
// progress view is U9b, so a download leads nowhere yet.
import type { ExportGradesState } from './ExportGradesSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-92a', state: { status: 'ready' } satisfies ExportGradesState, leads: { onDownload: null, onCancel: 'scr-73b' } },
		{ mockup: 'scr-92b', state: { status: 'no-students' } satisfies ExportGradesState, leads: { onDownload: null, onCancel: 'scr-75b' } },
		{ mockup: 'scr-92c', state: { status: 'offline' } satisfies ExportGradesState, leads: { onDownload: null, onCancel: 'scr-73c' } }
	]
} as const;
