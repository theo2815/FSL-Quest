// The gallery's sample states of SCR-12 (never imported by the app). The lesson names, the signs and their meanings
// are samples until the lesson content exists.
import type { LearnState } from './LearnScreen.state.ts';

const thankYou = { word: 's12b.word', others: ['s12b.other1', 's12b.other2'], box: 's12c.video' } as const;
const lesson2 = { title: 's09b.next.name', part: 0 } as const;
const later = { onClose: 'scr-10b', onNext: 'scr-13a', onBack: 'scr-12a', onHalf: null, onPause: null } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-12a',
			state: {
				header: { title: 's10.l1', part: 0 },
				count: { n: 1, total: 5 },
				sign: { word: 's12a.word', others: ['s12a.other1', 's12a.other2'], box: 's12a.photo', photo: true },
				resumed: true
			} satisfies LearnState,
			leads: { onClose: 'scr-10a', onNext: 'scr-12b', onBack: null, onHalf: null, onPause: null, onTryAgain: null }
		},
		{
			mockup: 'scr-12b',
			state: {
				header: lesson2,
				count: { n: 2, total: 5 },
				sign: { ...thankYou, box: 's12b.video', also: true },
				half: true,
				open: true
			} satisfies LearnState,
			leads: { ...later, onTryAgain: null }
		},
		{
			mockup: 'scr-12c',
			state: { header: lesson2, count: { n: 2, total: 5 }, sign: thankYou, media: 'loading' } satisfies LearnState,
			leads: { ...later, onTryAgain: null }
		},
		{
			mockup: 'scr-12d',
			state: {
				header: { ...lesson2, offline: true },
				count: { n: 2, total: 5 },
				sign: thankYou,
				media: 'missing'
			} satisfies LearnState,
			leads: { ...later, onTryAgain: 'scr-12c' }
		}
	]
} as const;
