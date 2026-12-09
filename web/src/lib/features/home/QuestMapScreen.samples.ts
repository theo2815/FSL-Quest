// The gallery's sample states of SCR-10 (never imported by the app). The lesson names are samples until the
// lesson list is final. Each `state` is a getter, so the gallery's language switch reaches the names.
import { t } from '#lib/data/text.svelte.ts';
import type { QuestMapState } from './QuestMapScreen.state.ts';

const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;
type Stop = QuestMapState['stops'][number];
// The five stops of the sample course, in order; each sample sets their status.
const l1 = (s: Partial<Stop>): Stop => ({ id: 'l1', name: t('s10.l1'), kind: 'lesson', status: 'locked', ...s });
const l2 = (s: Partial<Stop>): Stop => ({ id: 'l2', name: t('s10.l2'), kind: 'lesson', status: 'locked', ...s });
const l3 = (s: Partial<Stop>): Stop => ({ id: 'l3', name: t('s10.l3'), kind: 'lesson', status: 'locked', ...s });
const c1 = (s: Partial<Stop> = {}): Stop =>
	({ id: 'c1', name: t('s10.challenge'), kind: 'challenge', status: 'locked', opens: t('s10.opens.l3'), ...s });
const fq = (): Stop => ({ id: 'fq', name: t('s10.final'), kind: 'final', status: 'locked', opens: t('s10.opens.all') });

// IM-5: the "Pause motion" pair (S3), halfway through the course, online; its button opens the other one.
const midway = () =>
	({
		course: 'alphabet',
		firstVisit: false,
		offline: false,
		backup: 'backed-up',
		next: { id: 'l2', name: t('s10.l2'), started: true },
		stops: [l1({ status: 'completed' }), l2({ status: 'in-progress', next: true }), l3({ opens: t('s10.opens.l2') }), c1(), fq()]
	}) satisfies QuestMapState;
const midwayLeads = { onBack: 'scr-09b', onNext: 'scr-12a', onOpenStop: 'scr-12a', ...tabs } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-10a',
			get state() {
				return {
					course: 'alphabet',
					firstVisit: true,
					offline: false,
					backup: 'on-phone',
					next: { id: 'l1', name: t('s10.l1'), started: false },
					stops: [
						l1({ status: 'not-started', next: true }),
						l2({ opens: t('s10.opens.l1') }),
						l3({ opens: t('s10.opens.l2') }),
						c1(),
						fq()
					]
				} satisfies QuestMapState;
			},
			leads: { onBack: 'scr-09a', onNext: 'scr-11', onOpenStop: 'scr-11', onPractice: 'scr-36b', onProgress: 'scr-35b', onSettings: 'scr-38b', onTogglePause: null, onSignCheckLater: null }
		},
		{
			mockup: 'scr-10b',
			get state() {
				return {
					course: 'alphabet',
					firstVisit: false,
					offline: true,
					backup: 'waiting',
					next: { id: 'l3', name: t('s10.l3'), started: true },
					stops: [
						l1({ status: 'mastered' }),
						l2({ status: 'completed' }),
						l3({ status: 'in-progress', next: true }),
						c1({ needsInternet: true }),
						fq()
					]
				} satisfies QuestMapState;
			},
			leads: { onBack: 'scr-09b', onNext: 'scr-12a', onOpenStop: 'scr-12a', ...tabs, onTogglePause: null, onSignCheckLater: null }
		},
		{
			mockup: 'scr-10-playing',
			get state() {
				return { ...midway(), paused: false } satisfies QuestMapState;
			},
			leads: { ...midwayLeads, onTogglePause: 'scr-10-paused', onSignCheckLater: null }
		},
		{
			mockup: 'scr-10-paused',
			get state() {
				return { ...midway(), paused: true } satisfies QuestMapState;
			},
			leads: { ...midwayLeads, onTogglePause: 'scr-10-playing', onSignCheckLater: null }
		},
		{
			// F-067: every step of the course is done, so there is no next step and the map says what to do instead.
			mockup: 'scr-10-done',
			get state() {
				return {
					course: 'alphabet',
					firstVisit: false,
					offline: false,
					backup: 'on-phone',
					stops: [
						l1({ status: 'mastered' }),
						l2({ status: 'completed' }),
						l3({ status: 'mastered' }),
						c1({ status: 'completed', opens: undefined }),
						{ ...fq(), status: 'completed', opens: undefined }
					]
				} satisfies QuestMapState;
			},
			leads: { onBack: 'scr-09-done', onNext: null, onOpenStop: 'scr-11', onPractice: 'scr-36b', onProgress: 'scr-35-done', onSettings: 'scr-38b', onTogglePause: null, onSignCheckLater: null }
		},
		{
			// FR-134 (S3-14b): Lesson 1's quiz is passed and its Sign Check is not, so "Do Sign Check" shows under the map.
			mockup: 'scr-10-later',
			get state() {
				const m = midway();
				return { ...m, stops: [{ ...l1({ status: 'completed' }), signCheck: true }, ...m.stops.slice(1)] } satisfies QuestMapState;
			},
			leads: { ...midwayLeads, onSignCheckLater: 'scr-19', onTogglePause: null }
		}
	]
} as const;
