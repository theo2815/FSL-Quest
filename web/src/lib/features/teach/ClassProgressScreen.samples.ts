// The gallery's sample states of SCR-87 (never imported by the app). The class, the work, the names, the results and
// the time are samples. Jun Perez's skipped camera item is the one SCR-89a lists, so "1 Skipped (camera)" opens it.
import type { ClassProgressState } from './ClassProgressScreen.state.ts';

const work = [
	{ kind: 'lesson', title: 'Greetings' },
	{ kind: 'assigned', course: 'everyday', lesson: 3 },
	{ kind: 'exam', title: 'Alphabet Check 1' }
] as const;
const best = (right: number, skipped = 0) => ({ status: 'best', right, total: 10, skipped }) as const;
const students = [
	{ name: 'Ana Reyes', results: [{ status: 'completed' }, { status: 'not-started' }, best(8)] },
	{ name: 'Bea Mendoza', results: [{ status: 'mastered' }, { status: 'completed' }, best(9)] },
	{ name: 'Jun Perez', results: [{ status: 'in-progress' }, { status: 'not-started' }, best(7, 1)] },
	{ name: 'Leo Diaz', results: [{ status: 'not-started' }, { status: 'not-started' }, { status: 'not-started' }] },
	{ name: 'Maria Santos', results: [{ status: 'mastered' }, { status: 'in-progress' }, best(10)] }
] as const;
const page = { className: 'Grade 9 FSL Club', work: [...work], students: students.map((s) => ({ ...s, results: [...s.results] })) };
const leads = {
	onBack: 'scr-71a',
	onExamResults: 'scr-88a',
	onFlags: 'scr-89a',
	onSkipped: 'scr-89a',
	onExport: 'scr-92a',
	onWork: 'scr-73b',
	onStudents: 'scr-75a',
	onClassSettings: 'scr-91a',
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-70'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-87a', state: { ...page, status: 'ready' } satisfies ClassProgressState, leads },
		{ mockup: 'scr-87b', state: { ...page, status: 'none', students: [] } satisfies ClassProgressState, leads },
		{ mockup: 'scr-87c', state: { ...page, status: 'loading', students: [] } satisfies ClassProgressState, leads },
		{ mockup: 'scr-87d', state: { ...page, status: 'offline', saved: 'Dec 9, 4:12 PM' } satisfies ClassProgressState, leads }
	]
} as const;
