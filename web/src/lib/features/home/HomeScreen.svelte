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
	import BigCode from '#lib/ui/BigCode.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';

	let {
		state,
		onNext,
		onOpenCourse,
		onPractice,
		onProgress,
		onSettings,
		onOpenClass,
		onJoinClass,
		onOpenTeachClass,
		onCopyCode,
		onCreateClass
	}: { state: HomeState } & HomeEvents = $props();

	// SCR-52: a class's work, each an icon and words (FR-81, NFR-26). The due work is bold; what opens later
	// and "Ready offline" are quiet, so the most urgent stands out (AF-36, audit L819).
	const WORK = {
		'not-started': { icon: 'book-open', key: 's52.l1', quiet: false },
		'not-open': { icon: 'lock', key: 's52.e1', quiet: true }
	} as const;

	const COURSES = {
		alphabet: ['course.alphabet', 'course.alphabet.text'],
		everyday: ['course.everyday', 'course.everyday.text'],
		school: ['course.school', 'course.school.text'],
		health: ['course.health', 'course.health.text']
	} as const;
</script>

{#snippet nextStep()}
	<NextStep
		label={state.next.fromClass ? t('s52.next', { name: state.next.fromClass }) : t('s09.next')}
		name={t(state.next.name)}
		action={t(state.next.started ? 'btn.continue' : 'btn.start')}
		onstart={onNext}
		instruction
	/>
{/snippet}
{#snippet side()}{@render nextStep()}{/snippet}

<!-- On the first visit Bao and the Start card lead the content, above the courses, and Start is the only "go"; no
     side panel, so none is left empty when the character is hidden (AF-26). -->
<AppFrame side={state.firstVisit ? undefined : side}>
	{#snippet top()}<TopBar title={t('nav.home')} chips={chips(state.offline, state.backup)} />{/snippet}
	{#snippet nav()}<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />{/snippet}
	{#if state.firstVisit}<Mascot use="welcome" line={t('s09.bubble')} />{@render nextStep()}{/if}
	<h2>{state.name ? t('s09b.title', { name: state.name }) : t('s09.title')}</h2>
	{#if state.teaching}
		<!-- SCR-71: the classes the user teaches, calm sand cards; the character only when there are none. Each card says
		     its next work; a class whose code is on shows the code with "Copy code" under its card, which is one control
		     (AF-40, audit L993). -->
		{#if state.teaching.length}<Instruction icon="graduation-cap" text={t('s71.ins')} />{/if}
		<h3>{t('s71.teach')}</h3>
		{#if state.teaching.length}
			<ul>
				{#each state.teaching as c, i (i)}
					<li class:code={c.codeOn}>
						<CourseCard
							island="teach"
							icon="graduation-cap"
							title={c.name}
							text={t('s71.n', { n: c.students })}
							marks={[
								...(c.next ? [{ icon: 'clipboard-list', status: 'not-open', quiet: true, text: t('s52.e1', { work: c.next.title, date: c.next.date }) }] : []),
								c.codeOn
									? { icon: 'lock-open', status: 'code-on', text: t('mark.codeon') }
									: { icon: 'lock', tone: 'locked', status: 'code-off', text: t('mark.codeoff') }
							]}
							onopen={() => onOpenTeachClass?.(i)}
						/>
						<!-- The second kind, so Home keeps one main button: the next step's. -->
						{#if c.codeOn}<BigCode code={c.code}
								><Button kind="second" icon="copy" label={t('btn.copy')} onclick={() => onCopyCode?.(i)} /></BigCode
							>{/if}
					</li>
				{/each}
			</ul>
			<div><Button kind="second" icon="plus" label={t('btn.create')} onclick={onCreateClass} /></div>
		{:else}
			<!-- The key, not a "+": a "+" here read as a bullet above the button's own "+" (AF-40, audit L996). -->
			<EmptyState title={t('s71b.title')} icon="key-round" text={t('s71b.ins')} mascot={{ pose: 'rest', line: t('s71b.bubble') }}>
				<Button icon="plus" label={t('btn.create')} onclick={onCreateClass} />
			</EmptyState>
		{/if}
	{/if}
	{#if state.classes}
		{#if !state.teaching}<Instruction icon="users" text={t('s52.ins')} />{/if}
		<h3>{t(state.teaching ? 's71.joined' : 's52.classes')}</h3>
		{#if !state.classes.length}<p>{t('s71.nojoin')}</p>{:else}<ul>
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
								quiet: WORK[w.status].quiet,
								text: t(WORK[w.status].key, { work: w.title, date: w.date })
							})),
							...(c.ready ? [{ icon: 'download', status: 'downloaded', quiet: true, text: t('s52.ready') }] : [])
						]}
						onopen={() => onOpenClass?.(i)}
					/>
				</li>
			{/each}
		</ul>{/if}
		<!-- Beside the classes a user teaches, joining one is the quieter way. -->
		<div><Button kind={state.teaching ? 'quiet' : 'second'} icon="plus" label={t('btn.join')} onclick={onJoinClass} /></div>
	{/if}
	{#if state.classes || state.teaching}
		<h3>{t('s35.courses')}</h3>
	{:else if !state.firstVisit}
		<Instruction icon="map" text={t('s09b.ins')} />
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
	p {
		margin: 0;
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
	/* A class the user teaches with its code on: its card, then its code in a row of its own that the cards beside it
	   share, so the cards of one row stay one height and the card's stretch never covers the code (AF-40). */
	.code {
		display: grid;
		grid-row: span 2;
		grid-template-rows: subgrid;
		row-gap: var(--space-2);
	}
	@container app (min-width: 37.5em) {
		ul {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
</style>
