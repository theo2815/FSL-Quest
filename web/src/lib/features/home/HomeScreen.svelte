<script lang="ts">
	// SCR-09 Home (F-08; FR-22, FR-23, FR-125, FR-126): the 4 course cards, 3 locked until FSL Alphabet has a star in
	// every lesson, each locked card saying what opens it. The chips are SCR-40 (offline) and SCR-41 (backup).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import NextStep from '#lib/ui/NextStep.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import CourseCard from '#lib/ui/CourseCard.svelte';
	import { chips, mark, tabs } from './main.ts';
	import type { HomeEvents, HomeState } from './HomeScreen.state.ts';

	import Button from '#lib/ui/Button.svelte';

	let { state, onNext, onOpenCourse, onPractice, onProgress, onSettings, onOpenClass, onJoinClass }: { state: HomeState } & HomeEvents =
		$props();

	// SCR-52: a class's work, each an icon and words (FR-81, NFR-26).
	const WORK = {
		'not-started': { icon: 'book-open', key: 's52.l1' },
		'not-open': { icon: 'lock', key: 's52.e1' }
	} as const;

	const COURSES = {
		alphabet: ['course.alphabet', 'course.alphabet.text'],
		everyday: ['course.everyday', 'course.everyday.text'],
		school: ['course.school', 'course.school.text'],
		health: ['course.health', 'course.health.text']
	} as const;
</script>

<AppFrame>
	{#snippet top()}<TopBar title={t('nav.home')} chips={chips(state.offline, state.backup)} />{/snippet}
	{#snippet nav()}<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />{/snippet}
	{#snippet side()}
		{#if state.firstVisit}<Mascot use="welcome" line={t('s09.bubble')} />{/if}
		<NextStep
			label={t('s09.next')}
			name={t(state.next.name)}
			action={t(state.next.started ? 'btn.continue' : 'btn.start')}
			onstart={onNext}
		/>
	{/snippet}
	<h2>{state.name ? t('s09b.title', { name: state.name }) : t('s09.title')}</h2>
	{#if state.classes}
		<Instruction icon="users" text={t('s52.ins')} />
		<h3>{t('s52.classes')}</h3>
		<ul>
			{#each state.classes as c, i (i)}
				<li>
					<CourseCard
						island="class"
						icon="users"
						title={c.name}
						text={t('s52.by', { name: c.teacher })}
						marks={[
							...c.work.map((w) => ({
								icon: WORK[w.status].icon,
								status: w.status,
								text: t(WORK[w.status].key, { work: w.title, date: w.date })
							})),
							...(c.ready ? [{ icon: 'download', status: 'downloaded', text: t('s52.ready') }] : [])
						]}
						onopen={() => onOpenClass?.(i)}
					/>
				</li>
			{/each}
		</ul>
		<div><Button kind="second" icon="plus" label={t('btn.join')} onclick={onJoinClass} /></div>
		<h3>{t('s35.courses')}</h3>
	{:else}
		<Instruction icon="map" text={t(state.firstVisit ? 's09.ins' : 's09b.ins')} />
	{/if}
	<ul>
		{#each state.courses as course, i (course.id)}
			{@const locked = course.status === 'locked'}
			<li>
				<CourseCard
					title={t(COURSES[course.id][0])}
					text={t(locked ? 'course.opens' : COURSES[course.id][1])}
					marks={[mark(course.status)]}
					island={(i + 1) as 1 | 2 | 3 | 4}
					current={course.current}
					{locked}
					onopen={() => onOpenCourse(course.id)}
				/>
			</li>
		{/each}
	</ul>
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
	/* The cards: 1 column on a phone, 2 from a tablet (the frame's own width, so it follows the text size). */
	ul {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	@container app (min-width: 37.5em) {
		ul {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
</style>
