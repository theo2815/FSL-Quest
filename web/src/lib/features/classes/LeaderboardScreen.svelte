<script lang="ts">
	// SCR-59 Class leaderboard (F-29; FR-105 to FR-107): first name and last initial, class points, seen only by the
	// class and its teacher. The rank is the list's own number, never a colour. Only the student's own row says how far
	// the next place is; no row is marked for its place, the last one least of all (AF-39). No character, not even when
	// empty.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import { pointsText, reachLine, sections, tabs } from './main.ts';
	import type { LeaderboardEvents, LeaderboardState } from './LeaderboardScreen.state.ts';

	let { state, onBack, onWork, onResults, onPractice, onProgress, onSettings }: {
		state: LeaderboardState;
	} & LeaderboardEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('board', true, { onWork, onResults })}>
		{#if state.board.length}
			<InlineStatus icon="users" text={t('s59.who')} />
			<Instruction icon="star" text={t('s59.ins')} />
			<ol>
				{#each state.board as row, i (i)}
					{@const reach = reachLine(state.board, i)}
					<li aria-current={row.you ? 'true' : undefined}>
						<span class="rank">{i + 1}</span>
						<span class="name">
							{row.name}
							{#if row.you}<InlineStatus inline icon="user" status="you" text={t('s59.you')} />{/if}
						</span>
						<span class="points">{pointsText(row.points)}</span>
						{#if reach}<span class="reach">{reach}</span>{/if}
					</li>
				{/each}
			</ol>
		{:else}
			<EmptyState title={t('s59b.title')} icon="trophy" text={t('s59b.ins')} />
		{/if}
	</SubNav>
</AppFrame>

<style>
	/* Capped on a laptop, so a name and its points stay close. */
	ol {
		display: grid;
		gap: var(--space-2);
		max-inline-size: 40em;
		margin: 0;
		padding: 0;
		list-style: none;
	}
	/* The rank, the name and the points on one line while they fit; the points go under the name when they do not. */
	li {
		display: grid;
		grid-template-columns: 2.5em minmax(0, 1fr) auto;
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-3) var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--text-md) / var(--leading-body) var(--font-body);
		overflow-wrap: anywhere;
	}
	/* "You" is said in words with an icon; the thicker edge only helps the eye find the row. */
	li[aria-current] {
		border-width: 0.25rem;
		border-color: var(--c-text);
	}
	.rank {
		font: var(--text-xl) / var(--leading-tight) var(--font-display);
		text-align: center;
	}
	.name {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2);
		font-weight: var(--weight-strong);
	}
	.reach {
		grid-column: 2 / -1;
		font-size: var(--text-sm);
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	@container app (max-width: 22em) {
		li {
			grid-template-columns: 2.5em minmax(0, 1fr);
		}
		.points {
			grid-column: 2;
		}
	}
</style>
