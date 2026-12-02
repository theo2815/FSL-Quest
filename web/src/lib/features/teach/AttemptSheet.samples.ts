// The gallery's sample states of SCR-88's attempt sheet (never imported by the app). The names, the results, the
// devices and the times are samples.
import type { AttemptState } from './AttemptSheet.state.ts';

const leads = { onPass: 'scr-90a', onExcuse: 'scr-88a', onRedo: 'scr-88a', onDone: 'scr-88a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-88b',
			state: {
				kind: 'one',
				student: 'Jun Perez',
				n: 1,
				allowed: 2,
				result: { right: 7, total: 10 },
				started: 'Dec 8, 4:40 PM',
				ended: 'Dec 8, 5:00 PM',
				received: 'Dec 8, 6:15 PM',
				late: true,
				items: [
					{ n: 4, sign: 'tr.a', status: 'not-passed' },
					{ n: 5, sign: 'tr.c', status: 'skipped' }
				]
			} satisfies AttemptState,
			leads
		},
		{
			mockup: 'scr-88c',
			state: {
				kind: 'extra',
				student: 'Maria Santos',
				phones: 2,
				allowed: 2,
				attempts: [
					{ device: 'A', started: 'Dec 8, 9:10 AM', result: { right: 9, total: 10 }, counted: 'counted' },
					{ device: 'B', started: 'Dec 8, 9:40 AM', result: { right: 10, total: 10 }, counted: 'best' },
					{ device: 'A', started: 'Dec 8, 11:05 AM', result: { right: 8, total: 10 }, counted: 'not-counted' }
				]
			} satisfies AttemptState,
			leads
		}
	]
} as const;
