// The gallery's sample states of SCR-09, and of SCR-41, the backup chip, drawn in Home's top bar (never imported by the app).
import type { HomeState } from './HomeScreen.state.ts';

const firstVisit = {
	firstVisit: true,
	offline: false,
	backup: 'on-phone',
	next: { name: 's09.next.name', started: false },
	courses: [
		{ id: 'alphabet', status: 'not-started' },
		{ id: 'everyday', status: 'locked' },
		{ id: 'school', status: 'locked' },
		{ id: 'health', status: 'locked' }
	]
} satisfies HomeState;

const returning = {
	firstVisit: false,
	name: 'Ana',
	offline: false,
	backup: 'backed-up',
	next: { name: 's09b.next.name', started: true },
	courses: [
		{ id: 'alphabet', status: 'completed' },
		{ id: 'everyday', status: 'in-progress', current: true },
		{ id: 'school', status: 'not-started' },
		{ id: 'health', status: 'not-started' }
	]
} satisfies HomeState;

// SCR-52: logged in with one class. The class, the teacher, the work and the dates are samples.
const withClass = {
	...returning,
	next: { name: 'cl.l1', started: false },
	classes: [
		{
			name: 'Grade 9 FSL Club',
			teacher: 'Ms. Lea Cruz',
			work: [
				{ title: 'Greetings', status: 'not-started', date: 'Dec 5' },
				{ title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8' }
			],
			ready: true
		}
	]
} satisfies HomeState;

const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;
const guestTabs = { onPractice: 'scr-36b', onProgress: 'scr-35b', onSettings: 'scr-38b' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-09a', state: firstVisit, leads: { onNext: 'scr-10a', onOpenCourse: 'scr-10a', ...guestTabs } },
		{ mockup: 'scr-09b', state: returning, leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs } },
		{ mockup: 'scr-41-on-phone', state: firstVisit, leads: { onNext: 'scr-10a', onOpenCourse: 'scr-10a', ...guestTabs } },
		{ mockup: 'scr-41-backed-up', state: returning, leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs } },
		{
			mockup: 'scr-41-waiting',
			state: { ...returning, backup: 'waiting' } satisfies HomeState,
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs }
		},
		{
			mockup: 'scr-52',
			state: withClass,
			leads: { onNext: 'scr-54a', onOpenCourse: 'scr-10b', ...tabs, onOpenClass: 'scr-53a', onJoinClass: 'scr-50a' }
		}
	]
} as const;
