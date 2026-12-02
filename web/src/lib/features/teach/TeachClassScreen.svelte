<script lang="ts">
	// SCR-73 Class page, the teacher's (F-35, F-36; FR-73, FR-75, FR-81, FR-86, FR-89, FR-108, FR-125, NFR-32): the
	// join code in large letters with "Copy code", the class's work with how many students are done, and the ways to
	// add work. Calm: teal buttons, sand discs, the character only in the first-time tip of a class with no work.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import BigCode from '#lib/ui/BigCode.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { sections, tabs, workLine, workMark, workTitle } from './main.ts';
	import type { TeachClassEvents, TeachClassState } from './TeachClassScreen.state.ts';

	let {
		state,
		onBack,
		onCopy,
		onCodeTools,
		onOpenWork,
		onNewLesson,
		onAssign,
		onNewExam,
		onExport,
		onStudents,
		onResults,
		onClassSettings,
		onPractice,
		onProgress,
		onSettings
	}: { state: TeachClassState } & TeachClassEvents = $props();

	const ICONS = { lesson: 'book-open', assigned: 'tree-palm', exam: 'list-checks' } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={state.className}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={[state.offline ? { status: 'offline', text: t('chip.offline') } : { status: 'backed-up', text: t('chip.backedup') }]}
		/>
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('work', { onStudents, onResults, onClassSettings })}>
		{#if state.offline}
			<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s73c.off')} />
			<Instruction icon="wifi-off" text={t('s73c.ins')} />
		{/if}
		<BigCode
			label={t('s50.label')}
			code={state.code}
			off={!state.codeOn}
			state={t(state.codeOn ? 's73.on' : 's74c.off')}
			copy={t('btn.copy')}
			oncopy={onCopy}
		>
			<Button kind="second" icon="key-round" label={t('s73.tools')} off={state.offline} onclick={onCodeTools} />
		</BigCode>
		{#if state.work.length}
			{#if !state.offline}<Instruction icon="pencil" text={t('s73b.ins')} />{/if}
			<ul>
				{#each state.work as work, i (i)}
					<li>
						<ListRow
							calm
							icon={ICONS[work.kind]}
							title={workTitle(work)}
							notes={[workLine(work)]}
							status={workMark(work)}
							onopen={() => onOpenWork(i)}
						/>
					</li>
				{/each}
			</ul>
		{:else if !state.offline}
			<EmptyState title={t('s73a.title')} icon="share-2" text={t('s73a.ins')} mascot={{ pose: 'look', line: t('s73a.bubble') }}>
				<p>{t('s73a.none')}</p>
			</EmptyState>
		{/if}
		<ActionRow>
			<Button icon="plus" label={t('s73.newlesson')} off={state.offline} onclick={onNewLesson} />
			<Button kind="second" icon="tree-palm" label={t('s73.assign')} off={state.offline} onclick={onAssign} />
			<Button kind="second" icon="list-checks" label={t('s73.newexam')} off={state.offline} onclick={onNewExam} />
			{#if state.work.length}
				<Button kind="second" icon="download" label={t('s73.export')} off={state.offline} onclick={onExport} />
			{/if}
		</ActionRow>
	</SubNav>
</AppFrame>

<style>
	/* The work: 1 column on a phone, 2 from a tablet (the frame's own width, so it follows the text size). */
	ul {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	@container app (min-width: 37.5em) {
		ul {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
	p {
		margin: 0;
	}
</style>
