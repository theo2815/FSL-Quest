<script lang="ts">
	// SCR-10 Quest map (F-09; FR-24, FR-25, FR-125, FR-126): the course's islands on the sea (IM-9), one island button per
	// step in lesson order, each with one of the 5 marks in an icon and words; a locked island says what opens it. On the
	// first visit Bao stands on your next island with his line. The look, the route and the motion are the ui pieces'.
	import { onMount } from 'svelte';
	import { t } from '#lib/data/text.svelte.ts';
	import { paused, setPaused } from '#lib/data/motion.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import NextStep from '#lib/ui/NextStep.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import IslandMap from '#lib/ui/IslandMap.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import PathStop from '#lib/ui/PathStop.svelte';
	import { chips, mark, tabs } from './main.ts';
	import type { QuestMapEvents, QuestMapState } from './QuestMapScreen.state.ts';

	let { state, onBack, onNext, onOpenStop, onSignCheckLater, onPractice, onProgress, onSettings, onTogglePause }: { state: QuestMapState } & QuestMapEvents =
		$props();

	// Each course's folder in the map set (D17-3).
	const FOLDER = { alphabet: 'fsl-alphabet', everyday: 'everyday-fsl', school: 'fsl-for-school', health: 'fsl-for-healthcare' } as const;
	const steps = $derived.by(() => {
		let lesson = 0;
		return state.stops.map((s) =>
			s.kind === 'final' ? 'final-quest' : s.kind === 'challenge' ? 'challenge' : ++lesson
		);
	});

	// The Pause choice (S3): handed in by the app, or else this device's setting, so it is still there after a reload.
	const still = $derived(state.paused ?? paused());
	function togglePause() {
		if (state.paused === undefined) setPaused(!still);
		onTogglePause?.();
	}

	// Your next island is in view when the map opens, once the island pictures have their size.
	// FR-134: "Do Sign Check" for a lesson whose quiz is passed; a list under the map, so the islands do not move.
	const later = $derived(state.stops.filter((s) => s.signCheck));
	let map: HTMLElement;
	onMount(() => {
		const art = Array.from(map.querySelectorAll('img'), (img) => img.decode().catch(() => undefined));
		void Promise.all(art).then(() => map.querySelector('[aria-current="step"]')?.scrollIntoView({ block: 'nearest' }));
	});
</script>

{#snippet bao()}<Mascot use="next-step" small line={t('s10.bubble')} />{/snippet}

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
		{#if state.next}
			<NextStep
				label={t('s09.next')}
				name={state.next.name}
				action={t(state.next.started ? 'btn.continue' : 'btn.start')}
				onstart={onNext}
				instruction
			/>
		{:else}
			<Instruction icon="rotate-ccw" text={t('s10c.ins')} />
		{/if}
		{#if state.backup === 'waiting'}
			<InlineStatus icon="refresh-cw" status="waiting" text={t('s10.waiting')} />
		{/if}
	{/snippet}
	<!-- No instruction line: the Next step card and the "Next" tag already say where to go (AF-26). -->
	<div bind:this={map}>
		<IslandMap paused={still} onTogglePause={togglePause} pauseLabel={t('s10.motion.pause')} playLabel={t('s10.motion.play')}>
			{#each state.stops as stop, i (stop.id)}
				<PathStop
					status={stop.status}
					word={mark(stop.status).text}
					name={stop.name}
					course={FOLDER[state.course]}
					step={steps[i]}
					opens={stop.opens}
					next={stop.next ? t('mark.next') : undefined}
					needsInternet={stop.needsInternet ? t('s10.need') : undefined}
					guide={stop.next && state.firstVisit ? bao : undefined}
					onopen={() => onOpenStop(stop.id)}
				/>
			{/each}
		</IslandMap>
	</div>
	{#if later.length}
		<h3>{t('s10.later')}</h3>
		<ul>
			{#each later as stop (stop.id)}
				<li><ListRow icon="camera" title={stop.name} text={t('s10.later.text')} onopen={() => onSignCheckLater(stop.id)} /></li>
			{/each}
		</ul>
	{/if}
</AppFrame>

<style>
	h3 {
		margin: var(--space-2) 0 0;
		font: var(--weight-strong) var(--text-lg) / var(--leading-tight) var(--font-body);
	}
	ul {
		display: grid;
		gap: var(--space-3);
		max-inline-size: 40em;
		margin: 0;
		padding: 0;
		list-style: none;
	}
</style>
