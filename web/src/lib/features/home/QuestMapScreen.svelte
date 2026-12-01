<script lang="ts">
	// SCR-10 Quest map (F-09; FR-24, FR-25, FR-125, FR-126): one path, centred at every width, each stop with one of the
	// 5 marks in an icon and words; a locked stop says what opens it. The character is only the slot beside the next
	// stop on the first visit; what Bao does on the island is CH-11's.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import NextStep from '#lib/ui/NextStep.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import PathStop from '#lib/ui/PathStop.svelte';
	import { chips, mark, tabs } from './main.ts';
	import type { QuestMapEvents, QuestMapState } from './QuestMapScreen.state.ts';

	let { state, onBack, onNext, onOpenStop, onPractice, onProgress, onSettings }: { state: QuestMapState } & QuestMapEvents =
		$props();

	const ISLAND = { alphabet: 1, everyday: 2, school: 3, health: 4 } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t(`course.${state.course}`)}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={chips(state.offline, state.backup)}
		/>
	{/snippet}
	{#snippet nav()}<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />{/snippet}
	{#snippet side()}
		<NextStep
			label={t('s09.next')}
			name={t(state.next.name)}
			action={t(state.next.started ? 'btn.continue' : 'btn.start')}
			onstart={onNext}
		/>
		{#if state.backup === 'waiting'}
			<InlineStatus icon="refresh-cw" status="waiting" text={t('s10.waiting')} />
		{/if}
	{/snippet}
	<Instruction icon="arrow-right" text={t(state.firstVisit ? 's10.ins' : 's10b.ins')} />
	<div class="map"><ol>
		{#each state.stops as stop (stop.id)}
			<li>
				<PathStop
					status={stop.status}
					word={mark(stop.status).text}
					name={t(stop.name)}
					opens={stop.opens && t(stop.opens)}
					next={stop.next ? t('mark.next') : undefined}
					needsInternet={stop.needsInternet ? t('s10.need') : undefined}
					island={ISLAND[state.course]}
					onopen={() => onOpenStop(stop.id)}
				/>
				{#if stop.next && state.firstVisit}<Mascot use="next-step" small line={t('s10.bubble')} />{/if}
			</li>
		{/each}
	</ol></div>
</AppFrame>

<style>
	/* One path, centred at every width, a dashed line joining the stops; it winds a little when there is room. */
	.map {
		container: map / inline-size;
	}
	ol {
		position: relative;
		display: grid;
		justify-items: center;
		gap: var(--space-5);
		margin: 0;
		padding: var(--space-3) 0;
		list-style: none;
	}
	ol::before {
		content: '';
		position: absolute;
		inset-block: 0;
		inset-inline-start: calc(50% - 0.125rem);
		border-inline-start: 0.25rem dashed var(--c-sea-deep);
	}
	li {
		position: relative;
		display: flex;
		flex-wrap: wrap;
		justify-content: center;
		align-items: center;
		gap: var(--space-2);
		max-inline-size: 100%;
		/* The line shows between the stops, never through a stop's words. */
		background: var(--c-bg);
	}
	@container map (min-width: 30em) {
		li:nth-child(4n + 2) {
			translate: 4rem 0;
		}
		li:nth-child(4n) {
			translate: -4rem 0;
		}
	}
</style>
