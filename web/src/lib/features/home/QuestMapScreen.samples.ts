// The gallery's sample states of SCR-10 (never imported by the app). The lesson names are samples until the
// lesson list is final.
import type { QuestMapState } from './QuestMapScreen.state.ts';

const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-10a',
			state: {
				course: 'alphabet',
				firstVisit: true,
				offline: false,
				backup: 'on-phone',
				next: { name: 's10.l1', started: false },
				stops: [
					{ id: 'l1', name: 's10.l1', status: 'not-started', next: true },
					{ id: 'l2', name: 's10.l2', status: 'locked', opens: 's10.opens.l1' },
					{ id: 'l3', name: 's10.l3', status: 'locked', opens: 's10.opens.l2' },
					{ id: 'c1', name: 's10.challenge', status: 'locked', opens: 's10.opens.l3' },
					{ id: 'fq', name: 's10.final', status: 'locked', opens: 's10.opens.all' }
				]
			} satisfies QuestMapState,
			leads: { onBack: 'scr-09a', onNext: 'scr-11', onOpenStop: 'scr-11', onPractice: 'scr-36b', onProgress: 'scr-35b', onSettings: 'scr-38b' }
		},
		{
			mockup: 'scr-10b',
			state: {
				course: 'alphabet',
				firstVisit: false,
				offline: true,
				backup: 'waiting',
				next: { name: 's10.l3', started: true },
				stops: [
					{ id: 'l1', name: 's10.l1', status: 'mastered' },
					{ id: 'l2', name: 's10.l2', status: 'completed' },
					{ id: 'l3', name: 's10.l3', status: 'in-progress', next: true },
					{ id: 'c1', name: 's10.challenge', status: 'locked', opens: 's10.opens.l3', needsInternet: true },
					{ id: 'fq', name: 's10.final', status: 'locked', opens: 's10.opens.all' }
				]
			} satisfies QuestMapState,
			leads: { onBack: 'scr-09b', onNext: 'scr-12a', onOpenStop: 'scr-12a', ...tabs }
		}
	]
} as const;
