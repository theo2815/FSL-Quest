<script lang="ts">
	// SCR-87 Class progress (F-44; FR-108, FR-125, NFR-15, NFR-26, NFR-37): each student's state or best result for every
	// class lesson, assigned lesson and exam, skipped camera items marked; class work only, and the page says so. A table
	// from 37.5em of its own width, one card per student under it. No character in the table.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import Table from '#lib/ui/Table.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { resultMarks, sections, tabs, workTitle } from './main.ts';
	import type { ClassProgressEvents, ClassProgressState } from './ClassProgressScreen.state.ts';

	let {
		state,
		onBack,
		onExamResults,
		onFlags,
		onExport,
		onWork,
		onStudents,
		onClassSettings,
		onPractice,
		onProgress,
		onSettings
	}: { state: ClassProgressState } & ClassProgressEvents = $props();

	const chips = $derived(
		state.status === 'loading'
			? []
			: [state.status === 'offline' ? { status: 'offline' as const, text: t('chip.offline') } : { status: 'backed-up' as const, text: t('chip.backedup') }]
	);
	const rows = $derived(state.students.map((s) => ({ head: s.name, cells: s.results.map((r) => ({ marks: resultMarks(r) })) })));
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} {chips} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('results', { onWork, onStudents, onClassSettings })}>
		{#if state.status === 'none'}
			<EmptyState title={t('s87b.title')} icon="book-open" text={t('s87b.ins')} mascot={{ pose: 'rest', line: t('s87b.bubble') }}>
				<Button kind="second" icon="book-open" label={t('s73.work')} onclick={onWork} />
			</EmptyState>
		{:else}
			<h2>{t('s87.title')}</h2>
			{#if state.status === 'loading'}
				<Loading text={t('s87c.load')} />
				<Instruction icon="circle-dashed" text={t('s87c.ins')} />
			{:else}
				{#if state.status === 'offline'}
					<InlineStatus icon="wifi-off" tone="offline" status="offline" text={t('s87d.saved', { date: state.saved ?? '' })} />
					<Instruction icon="wifi-off" text={t('s87d.ins')} />
				{:else}
					<Instruction icon="clipboard-list" text={t('s87.ins')} />
				{/if}
				<InlineStatus icon="eye-off" text={t('s87.only')} />
				<Table
					caption={t('s87.cap', { n: state.students.length })}
					columns={[t('s87.h.student'), ...state.work.map(workTitle)]}
					{rows}
				/>
				{#if state.status === 'ready'}
					<ActionRow>
						<Button kind="second" icon="list-checks" label={t('s87.examres')} onclick={onExamResults} />
						<Button kind="second" icon="flag" label={t('s87.flags')} onclick={onFlags} />
						<Button kind="second" icon="download" label={t('s73.export')} onclick={onExport} />
					</ActionRow>
				{/if}
			{/if}
		{/if}
	</SubNav>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
