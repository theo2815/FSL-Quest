<script lang="ts">
	// SCR-61 My class results (F-31; FR-100, FR-110, FR-111, FR-113): each piece of class work with its result as a
	// count of items, never a percent, and each noted item with the teacher's decision in words and an icon. What the
	// student can do now comes first, under "Needs you"; then one card per piece of work, its items as flat rows, at
	// every width, so nothing scrolls sideways (NFR-37). The character rests only when empty.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ResultLine from '#lib/ui/ResultLine.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { needsYou, notedRow, redoable, resultLines, sections, tabs } from './main.ts';
	import type { MyResultsEvents, MyResultsState } from './MyResultsScreen.state.ts';

	let { state, onBack, onWork, onLeaderboard, onRedo, onPractice, onProgress, onSettings }: {
		state: MyResultsState;
	} & MyResultsEvents = $props();

	const ICONS = { lesson: 'book-open', exam: 'list-checks' } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('results', state.leaderboard, { onWork, onLeaderboard })}>
		{#if state.results.length}
			{@const needs = needsYou(state.results)}
			<!-- The redo line only while a redo is allowed (AF-39). -->
			{#if needs.length}
				<Instruction icon="refresh-cw" text={t('s61.ins')} />
				<Group title={t('s61.needs')} icon="refresh-cw">
					{#each needs as { w, work, item } (`${w}-${item.n}`)}
						{@const row = notedRow(item)}
						<ListRow flat title={row.title} status={row.mark} notes={[work]}>
							<Button icon="refresh-cw" label={t('s61.redobtn')} onclick={() => onRedo(w, item.n)} />
						</ListRow>
					{/each}
				</Group>
			{:else}
				<Instruction icon="book-open" text={t('s61.ins0')} />
			{/if}
			<ul>
				{#each state.results as work, w (w)}
					{@const lines = resultLines(work)}
					<li>
						<Group title={work.title} icon={ICONS[work.kind]}>
							<p>{lines.meta}</p>
							{#if lines.count}<ResultLine small text={lines.count} />{/if}
							{#if lines.mark}<InlineStatus {...lines.mark} />{/if}
							{#each work.items.filter((item) => !redoable(item)) as item (item.n ?? item.sign.id)}
								{@const row = notedRow(item)}
								<ListRow flat title={row.title} status={row.mark} notes={row.why ? [row.why] : []} />
							{/each}
						</Group>
					</li>
				{/each}
			</ul>
		{:else}
			<EmptyState title={t('s61b.title')} icon="book-open" text={t('s61b.ins')} mascot={{ pose: 'rest', line: t('s61b.bubble') }}>
				<Button icon="book-open" label={t('s53.work')} onclick={onWork} />
			</EmptyState>
		{/if}
	</SubNav>
</AppFrame>

<style>
	ul {
		display: grid;
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	p {
		margin: 0;
		color: var(--c-text-2);
	}
</style>
