// The gallery's sample states of SCR-09, and of SCR-41, the backup chip, drawn in Home's top bar (never imported by the app).
// Each `state` is a getter, so the gallery's language switch reaches the next step's name.
import { t } from '#lib/data/text.svelte.ts';
import type { HomeState } from './HomeScreen.state.ts';

const firstVisit = () =>
	({
		firstVisit: true,
		offline: false,
		backup: 'on-phone',
		next: { id: 'lesson-alphabet-1', name: t('s09.next.name'), started: false },
		courses: [
			{ id: 'alphabet', status: 'not-started' },
			{ id: 'everyday', status: 'locked' },
			{ id: 'school', status: 'locked' },
			{ id: 'health', status: 'locked' }
		]
	}) satisfies HomeState;

const returning = () =>
	({
		firstVisit: false,
		name: 'Ana',
		offline: false,
		backup: 'backed-up',
		next: { id: 'lesson-everyday-2', name: t('s09b.next.name'), started: true },
		courses: [
			{ id: 'alphabet', status: 'completed' },
			{ id: 'everyday', status: 'in-progress', current: true },
			{ id: 'school', status: 'not-started' },
			{ id: 'health', status: 'not-started' }
		]
	}) satisfies HomeState;

// SCR-52: logged in with one class. The class, the teacher, the work and the dates are samples.
const withClass = () =>
	({
		...returning(),
		next: { id: 'cl-l1', name: t('cl.l1'), started: false, fromClass: 'Grade 9 FSL Club' },
		classes: [
			{
				id: 'class-grade-9',
				name: 'Grade 9 FSL Club',
				teacher: 'Ms. Lea Cruz',
				work: [
					{ title: 'Greetings', status: 'not-started', date: 'Dec 5' },
					{ title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8' }
				],
				ready: true
			}
		]
	}) satisfies HomeState;

// SCR-71: teacher mode on. The teacher, the classes, the counts, the codes, the work and the date are samples.
const teacher = () => ({ ...returning(), name: 'Lea' }) satisfies HomeState;
const teaching = () =>
	({
		...teacher(),
		teaching: [
			{ id: 'class-grade-9', name: 'Grade 9 FSL Club', students: 5, code: 'HX7RP3', codeOn: true, next: { title: 'Alphabet Check 1', date: 'Dec 8' } },
			{ id: 'class-grade-8', name: 'Grade 8 Sign Buddies', students: 12, code: 'KM4TQ9', codeOn: false }
		],
		classes: []
	}) satisfies HomeState;

const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;
// A teacher's Settings tab opens Settings with teacher mode on (SCR-70).
const teachTabs = { ...tabs, onSettings: 'scr-70' } as const;
const guestTabs = { onPractice: 'scr-36b', onProgress: 'scr-35b', onSettings: 'scr-38b' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-09a',
			get state() {
				return firstVisit();
			},
			leads: { onNext: 'scr-10a', onOpenCourse: 'scr-10a', ...guestTabs }
		},
		{
			mockup: 'scr-09b',
			get state() {
				return returning();
			},
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs }
		},
		{
			// F-067: every Final Quest passed, so there is no next step and Home says what to do instead.
			mockup: 'scr-09-done',
			get state() {
				return {
					firstVisit: false,
					offline: false,
					backup: 'on-phone',
					courses: [
						{ id: 'alphabet', status: 'completed' },
						{ id: 'everyday', status: 'completed' },
						{ id: 'school', status: 'completed' },
						{ id: 'health', status: 'completed' }
					]
				} satisfies HomeState;
			},
			leads: { onNext: null, onOpenCourse: 'scr-10-done', ...guestTabs, onProgress: 'scr-35-done' }
		},
		{
			mockup: 'scr-41-on-phone',
			get state() {
				return firstVisit();
			},
			leads: { onNext: 'scr-10a', onOpenCourse: 'scr-10a', ...guestTabs }
		},
		{
			mockup: 'scr-41-backed-up',
			get state() {
				return returning();
			},
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs }
		},
		{
			mockup: 'scr-41-waiting',
			get state() {
				return { ...returning(), backup: 'waiting' } satisfies HomeState;
			},
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...tabs }
		},
		{
			mockup: 'scr-52',
			get state() {
				return withClass();
			},
			leads: { onNext: 'scr-54a', onOpenCourse: 'scr-10b', ...tabs, onOpenClass: 'scr-53a', onJoinClass: 'scr-50a' }
		},
		{
			mockup: 'scr-71a',
			get state() {
				return teaching();
			},
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...teachTabs, onOpenTeachClass: 'scr-73b', onCopyCode: null, onCreateClass: 'scr-72a', onJoinClass: 'scr-50a' }
		},
		{
			mockup: 'scr-71b',
			get state() {
				return { ...teacher(), teaching: [] } satisfies HomeState;
			},
			leads: { onNext: 'scr-10b', onOpenCourse: 'scr-10b', ...teachTabs, onCreateClass: 'scr-72a' }
		}
	]
} as const;
