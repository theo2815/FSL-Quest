<script lang="ts">
	// SCR-88 Exam results (F-43; FR-100, FR-104, NFR-37, NFR-42, NFR-43): every student's attempts, the best one, and what
	// to check: skipped camera items, "Received late", extra attempts. "Open" shows one attempt as a sheet. Results are
	// items right, never a percent; a note is an icon and words, never a colour alone. No character in the table.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Table, { type Row } from '#lib/ui/Table.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { examNotes, resultMarks, sections, tabs } from './main.ts';
	import type { ExamResultsEvents, ExamResultsState } from './ExamResultsScreen.state.ts';

	let {
		state,
		onBack,
		onOpen,
		onEditExam,
		onFlags,
		onWork,
		onStudents,
		onClassSettings,
		onPractice,
		onProgress,
		onSettings
	}: { state: ExamResultsState } & ExamResultsEvents = $props();

	const rows: Row[] = $derived(
		state.students.map((s, i) => ({
			head: s.name,
			cells: [
				s.extra ? t('tr.a3got', { n: s.attempts + s.extra, count: s.attempts }) : t('tr.a1of2', { n: s.attempts, total: state.allowed }),
				{
					marks: s.best
						? resultMarks({ status: 'best', ...s.best })
						: [{ icon: 'circle', tone: 'plain', status: 'not-started', text: t('s88.none') }]
				},
				{
					marks: examNotes(s),
					...(s.attempts ? { action: { label: t('s88.open'), icon: 'eye', onclick: () => onOpen(i) } } : {})
				}
			]
		}))
	);
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.title} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} chips={[{ status: 'backed-up', text: t('chip.backedup') }]} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('results', { onWork, onStudents, onClassSettings })}>
		{#if state.status === 'not-open'}
			<EmptyState title={t('s88d.title')} icon="timer" text={t('s88d.ins')} mascot={{ pose: 'rest', line: t('s88d.bubble') }}>
				<p>{t('s53.e1.meta', { date: state.date })}</p>
			</EmptyState>
		{:else}
			<h2>{state.title}</h2>
			<p>{t('s88.meta', { date: state.date, n: state.allowed })}</p>
			<Instruction icon="clipboard-list" text={t('s88.ins')} />
			<InlineStatus icon="trophy" text={t('s88.best')} />
			<Table caption={t('s71.n', { n: state.students.length })} columns={[t('s87.h.student'), t('s88.h.att'), t('s88.h.best'), t('s88.h.notes')]} {rows} />
			<ActionRow>
				<Button kind="second" icon="pencil" label={t('s83c.title')} onclick={onEditExam} />
				<Button kind="second" icon="flag" label={t('s87.flags')} onclick={onFlags} />
			</ActionRow>
		{/if}
	</SubNav>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	p {
		margin: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
	}
</style>
