<script lang="ts">
	// SCR-35 Progress (F-20, F-17; FR-65): stars, points, badges and how much of each course is done, the same numbers
	// as the quest maps. The percent is course progress, never a score for a sign. Empty: what to do first.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import NextStep from '#lib/ui/NextStep.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import CourseCard from '#lib/ui/CourseCard.svelte';
	import Badge from '#lib/ui/Badge.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ProgressEvents, ProgressState } from './ProgressScreen.state.ts';

	let { state, onOpenCourse, onNext, onHome, onPractice, onSettings }: { state: ProgressState } & ProgressEvents =
		$props();

	const COURSES = {
		alphabet: 'course.alphabet',
		everyday: 'course.everyday',
		school: 'course.school',
		health: 'course.health'
	} as const;
	const MARKS = {
		'not-started': { icon: 'circle', key: 'mark.notstarted', tone: 'plain' },
		'in-progress': { icon: 'circle-dot', key: 'mark.inprogress', tone: 'plain' },
		completed: { icon: 'circle-check', key: 'mark.completed', tone: 'right' }
	} as const;
	const BADGES = {
		first: ['badge.first', 'badge.first.rule'],
		alpha: ['badge.alpha', 'badge.alpha.rule'],
		perfect: ['badge.perfect', 'badge.perfect.rule'],
		camera: ['badge.camera', 'badge.camera.rule'],
		health: ['badge.health', 'badge.health.rule'],
		quest: ['badge.quest', 'badge.quest.rule']
	} as const;
	const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup', waiting: 'chip.waiting' } as const;
</script>

{#snippet next()}
	<NextStep
		label={t('s09.next')}
		name={t(state.next.name)}
		action={t(state.next.started ? 'btn.continue' : 'btn.start')}
		onstart={onNext}
	/>
{/snippet}

<!-- The side panel only when there is progress: the empty state holds its own way forward. -->
<AppFrame side={state.done ? next : undefined}>
	{#snippet top()}
		<TopBar
			title={t('nav.progress')}
			chips={[
				...(state.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
				{ status: state.backup, text: t(BACKUP[state.backup]) }
			]}
		/>
	{/snippet}
	{#snippet nav()}
		<NavTabs
			label={t('nav.label')}
			tabs={[
				{ label: t('nav.home'), icon: 'house', onselect: onHome },
				{ label: t('nav.practice'), icon: 'rotate-ccw', onselect: onPractice },
				{ label: t('nav.progress'), icon: 'trophy', current: true },
				{ label: t('nav.settings'), icon: 'settings', onselect: onSettings }
			]}
		/>
	{/snippet}
	<h2>{t('s35.title')}</h2>
	{#if state.done}
		{@const done = state.done}
		<Instruction icon="map" text={t('s35.ins')} />
		<Facts
			items={[
				{ icon: 'star', head: t('s35.stars', done.stars), text: t('s35.stars.of', done.stars) },
				{ icon: 'trophy', head: t('s35.points', { n: done.points }), text: t('s35.points.best') },
				{ icon: 'award', head: t('s35.badges', done.badges), text: t('s35.badges.of', done.badges) }
			]}
		/>
		<h3>{t('s35.courses')}</h3>
		<ul class="cards">
			{#each done.courses as course, i (course.id)}
				{@const m = MARKS[course.status]}
				<li>
					<CourseCard
						title={t(COURSES[course.id])}
						text={t('s35.p', { n: course.percent })}
						progress={course.percent}
						marks={[{ icon: m.icon, tone: m.tone, status: course.status, text: t(m.key) }]}
						island={(i + 1) as 1 | 2 | 3 | 4}
						onopen={() => onOpenCourse(course.id)}
					/>
				</li>
			{/each}
		</ul>
		<h3>{t('s35.badgehead')}</h3>
		<ul class="badges">
			{#each done.badgeList as badge (badge.id)}
				<li>
					<Badge
						earned={badge.earned}
						name={t(BADGES[badge.id][0])}
						rule={t(BADGES[badge.id][1])}
						state={t(badge.earned ? 'badge.earned' : 'badge.notyet')}
					/>
				</li>
			{/each}
		</ul>
	{:else}
		<EmptyState
			title={t('s35b.title')}
			icon="play"
			text={t('s35b.ins')}
			mascot={{ use: 'empty-progress', line: t('s35b.bubble') }}
		>
			<Button kind="go" icon="play" label={t('btn.start')} onclick={onNext} />
		</EmptyState>
	{/if}
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	h3 {
		margin: var(--space-2) 0 0;
		font: var(--weight-strong) var(--text-lg) / var(--leading-tight) var(--font-body);
	}
	ul {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	/* Cards 1 column on a phone, 2 from a tablet; badges 2 then 3 (the frame's own width, so it follows the text size). */
	.badges {
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 10em), 1fr));
		gap: var(--space-3);
	}
	@container app (min-width: 37.5em) {
		.cards {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
</style>
