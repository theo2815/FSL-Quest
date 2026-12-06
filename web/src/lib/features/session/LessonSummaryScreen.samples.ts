// The gallery's sample states of SCR-24 (never imported by the app). The stars, points, badges, cards and lessons are samples.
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
					badges: [
						{ name: t('badge.first'), rule: t('badge.first.rule') },
						{ name: t('badge.perfect'), rule: t('badge.perfect.rule') }
					],
					cardsOpened: [t('course.everyday'), t('course.school'), t('course.health')],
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
				return {
					header,
					lesson: 1,
					again: true,
					stars: 3,
					badges: [
						{ name: t('badge.first'), rule: t('badge.first.rule') },
						{ name: t('badge.perfect'), rule: t('badge.perfect.rule') }
					],
					cardsOpened: [t('course.everyday'), t('course.school'), t('course.health')],
					next: t('s10.l2')
				} satisfies LessonSummaryState;
			},
			leads: { onClose: 'scr-10a', onContinue: 'scr-10b', onSeeBadge: 'scr-25' }
		},
		{
			// Mastered in a lesson with no camera step: the line does not claim a Sign Check (FR-48).
			mockup: 'scr-24-nocamera',
			get state() {
				return {
					header: { ...header, noCamera: true },
					lesson: 1,
					mastered: true,
					stars: 2,
					points: 60,
					badges: [{ name: t('badge.first'), rule: t('badge.first.rule') }],
					next: t('s10.l2'),
					opened: true,
					island: { n: 2, topic: t('bao.lesson.topic.l2') }
				} satisfies LessonSummaryState;
			},
			leads: { onClose: 'scr-10a', onContinue: 'scr-10b', onSeeBadge: 'scr-25' }
		}
	]
} as const;
