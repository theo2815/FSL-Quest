// The gallery's sample states of SCR-73 (never imported by the app). The class, the code, the work and the dates are
// samples. The builders, the results, the class settings and the export are U8b and U9: they lead nowhere yet.
import type { TeachClassState } from './TeachClassScreen.state.ts';

const page = { className: 'Grade 9 FSL Club', code: 'HX7RP3', codeOn: true, offline: false };
const work = [
	{ kind: 'lesson', title: 'Greetings', status: 'published', date: 'Dec 5', done: { n: 3, total: 5 } },
	{ kind: 'lesson', title: 'Colors', status: 'draft' },
	{ kind: 'assigned', course: 'everyday', lesson: 3, status: 'assigned', date: 'Dec 6', done: { n: 1, total: 5 } },
	{ kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' }
] as const;
const leads = {
	onBack: 'scr-71a',
	onCopy: null,
	onCodeTools: 'scr-74a',
	onOpenWork: null,
	onNewLesson: null,
	onAssign: null,
	onNewExam: null,
	onExport: null,
	onStudents: 'scr-75a',
	onResults: null,
	onClassSettings: null,
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-70'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-73a', state: { ...page, work: [] } satisfies TeachClassState, leads: { ...leads, onStudents: 'scr-75b' } },
		{ mockup: 'scr-73b', state: { ...page, work: [...work] } satisfies TeachClassState, leads },
		{
			mockup: 'scr-73c',
			state: { ...page, offline: true, work: [...work] } satisfies TeachClassState,
			leads: { ...leads, onCodeTools: 'scr-74d' }
		}
	]
} as const;
