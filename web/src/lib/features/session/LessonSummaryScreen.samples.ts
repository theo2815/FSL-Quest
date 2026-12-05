// The gallery's sample states of SCR-24 (never imported by the app). The stars, points, badge and lessons are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { LessonSummaryState } from './LessonSummaryScreen.state.ts';

const header = { title: 's10.l1' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-24a',
			get state() {
				return {
					header,
					lesson: 1,
					mastered: true,
					stars: 2,
					points: 60,
					badge: 'badge.first',
					next: t('s10.l2'),
					opened: true,
					island: { n: 2, topic: t('bao.lesson.topic.l2') }
				} satisfies LessonSummaryState;
			},
			leads: { onClose: 'scr-10a', onContinue: 'scr-10b', onSeeBadge: 'scr-25' }
		},
		{
			mockup: 'scr-24b',
			get state() {
				return { header, lesson: 1, again: true, stars: 3, next: t('s10.l2') } satisfies LessonSummaryState;
			},
			leads: { onClose: 'scr-10a', onContinue: 'scr-10b', onSeeBadge: null }
		}
	]
} as const;
