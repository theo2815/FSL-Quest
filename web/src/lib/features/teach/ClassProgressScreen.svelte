<script lang="ts">
	// SCR-87 Class progress (F-44; FR-108, FR-111, FR-125, NFR-15, NFR-26, NFR-37): each student's state or best result
	// for every class lesson, assigned lesson and exam, skipped camera items marked; class work only, and the page says
	// so. A table from 37.5em of its own width, one card per student under it. No character in the table. The ways on
	// (exam results, flags, export) and a count come before the table; the students to follow up come first and the
	// others fold away (AF-43); a skipped camera item opens its flag.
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
	import Disclosure from '#lib/ui/Disclosure.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { needsLook, resultMarks, sections, tabs, workTitle, type WorkResult } from './main.ts';
	import type { ClassProgressEvents, ClassProgressState } from './ClassProgressScreen.state.ts';

	let {
		state,
		onBack,
		onExamResults,
		onFlags,
		onSkipped,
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
	// Online, "1 Skipped (camera)" is a quiet button to that item's flag; offline it stays a mark, as the flags need the internet.
	const cell = (r: WorkResult, student: number, work: number) =>
		r.status === 'best' && r.skipped && state.status === 'ready'
			? {
					marks: resultMarks({ ...r, skipped: 0 }),
					action: { label: t('s87.skip1', { n: r.skipped }), icon: 'camera-off', onclick: () => onSkipped(student, work) },
					under: true
				}
			: { marks: resultMarks(r) };
	const rows = $derived(state.students.map((s, i) => ({ look: needsLook(s.results), head: s.name, cells: s.results.map((r, w) => cell(r, i, w)) })));
	// If nobody needs a look, every student shows and nothing folds.
	const shown = $derived(rows.some((r) => r.look) ? rows.filter((r) => r.look) : rows);
	const folded = $derived(rows.filter((r) => !shown.includes(r)));
	const notStarted = $derived(state.students.filter((s) => s.results.some((r) => r.status === 'not-started')).length);
	const columns = $derived([t('s87.h.student'), ...state.work.map(workTitle)]);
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
				{#if state.status === 'ready'}
					<ActionRow>
						<Button kind="second" icon="list-checks" label={t('s87.examres')} onclick={onExamResults} />
						<Button kind="second" icon="flag" label={t('s87.flags')} onclick={onFlags} />
						<Button kind="second" icon="download" label={t('s73.export')} onclick={onExport} />
					</ActionRow>
				{/if}
				{#if notStarted}<InlineStatus icon="circle" text={t('s87.count', { n: notStarted, total: state.students.length })} />{/if}
				<Table caption={t('s87.cap', { n: shown.length })} {columns} rows={shown} />
				{#if folded.length}
					<Disclosure icon="users" label={t('s87.more', { n: folded.length })}>
						<Table caption={t('s87.cap', { n: folded.length })} {columns} rows={folded} />
					</Disclosure>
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
