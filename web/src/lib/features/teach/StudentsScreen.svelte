<script lang="ts">
	// SCR-75 Students list (F-37; FR-06, FR-76, NFR-15, NFR-37): each student's name, joined date and class work done, and
	// a quiet "Remove" that only opens its confirm (SCR-76, OS-2). A table from 37.5em of its own width, one card per
	// student under it, never a sideways scroll. Empty: share the code.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Table from '#lib/ui/Table.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import BigCode from '#lib/ui/BigCode.svelte';
	import { sections, tabs } from './main.ts';
	import type { StudentsEvents, StudentsState } from './StudentsScreen.state.ts';

	let { state, onBack, onCopy, onRemove, onWork, onResults, onClassSettings, onPractice, onProgress, onSettings }: {
		state: StudentsState;
	} & StudentsEvents = $props();

	const rows = $derived(
		state.students.map((s, i) => ({
			head: s.name,
			cells: [
				s.joined,
				t('s75.done', { n: s.done, total: state.work }),
				{
					action: { label: t('btn.remove'), icon: 'user-minus', kind: 'warn' as const, note: t('s75.remove.why'), onclick: () => onRemove(i) },
					beside: true
				}
			]
		}))
	);
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={state.className}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={[{ status: 'backed-up', text: t('chip.backedup') }]}
		/>
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('students', { onWork, onResults, onClassSettings })}>
		{#if state.students.length}
			<Instruction icon="users" text={t('s75.ins')} />
			<Table
				caption={t('s71.n', { n: state.students.length })}
				columns={[t('s75.h.name'), t('s75.h.joined'), t('s75.h.done'), t('s75.h.act')]}
				{rows}
			/>
		{:else}
			<EmptyState title={t('s75b.title')} icon="share-2" text={t('s75b.ins')} mascot={{ pose: 'rest', line: t('s75b.bubble') }}>
				<BigCode code={state.code} copy={t('btn.copy')} oncopy={onCopy} />
			</EmptyState>
		{/if}
	</SubNav>
</AppFrame>
