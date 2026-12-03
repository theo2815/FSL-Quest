<script lang="ts">
	// SCR-58 Exam review (F-28; FR-102, FR-110): answer by answer, only after the close time; before it, the result and
	// when the answers open. Each result is an icon and words; a missed or skipped camera item can be flagged.
	// No character.
	import { oneLine, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import ResultLine from '#lib/ui/ResultLine.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { examRow } from './main.ts';
	import type { ExamReviewEvents, ExamReviewState } from './ExamReviewScreen.state.ts';

	let { state, onBack, onFlag }: { state: ExamReviewState } & ExamReviewEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.title} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />
	{/snippet}
	{#if state.opens}
		<CardScreen>
			<h2>{t('s58.title')}</h2>
			<InlineStatus icon="lock" tone="locked" status="not-open" text={t('s57.review', { date: oneLine(state.opens) })} />
			<ResultLine text={t('s57.res', state.result)} />
			<Instruction icon="timer" text={t('s58b.ins')} />
			<ActionRow><Button kind="second" icon="arrow-left" label={t('s57.back')} onclick={onBack} /></ActionRow>
		</CardScreen>
	{:else}
		<FocusScreen>
			<h2>{t('s58.title')}</h2>
			<ResultLine text={t('s57.res', state.result)} />
			<Instruction icon="flag" text={t('s58.ins')} />
			<ol>
				{#each state.items as item (item.n)}
					{@const row = examRow(item)}
					<li>
						<ListRow
							title={row.title}
							status={row.mark}
							actions={row.flag ? [{ icon: 'flag', label: t('s57.flag'), onclick: () => onFlag(item.n) }] : []}
						/>
					</li>
				{/each}
			</ol>
		</FocusScreen>
	{/if}
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	/* Every item, compact: one column on a phone, two where they fit. */
	ol {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 17rem), 1fr));
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	/* Each row fills its cell, so two rows side by side end level. */
	li {
		display: grid;
	}
</style>
