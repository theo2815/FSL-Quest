<script lang="ts">
	// The bar at the top of every screen: back or close, the title, up to 2 status chips (FR-125, FR-126), and under them
	// the lesson parts (StepParts) or the exam countdown, always in view (FR-98). Long titles break; nothing is cut off.
	import type { Snippet } from 'svelte';
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';
	import ProgressBar from './ProgressBar.svelte';
	import StatusChip, { type ChipStatus } from './StatusChip.svelte';

	type Props = {
		title: string;
		/** Back (an arrow) or close (a cross), with its name for a screen reader. */
		exit?: { kind: 'back' | 'close'; label: string; onclick?: () => void };
		/** Up to 2 chips, such as offline and backed up; the exam countdown is the time-left chip. */
		chips?: { status: ChipStatus; text: string }[];
		/** The exam's time-left bar under the countdown chip: `label` is its name. */
		time?: { value: number; max: number; label: string };
		/** A row under the title, such as StepParts. */
		children?: Snippet;
	};
	let { title, exit, chips = [], time, children }: Props = $props();
</script>

<header class="topbar" class:timed={!!time}>
	<div class="line">
		{#if exit}
			<Button kind="quiet" iconOnly icon={exit.kind === 'back' ? 'arrow-left' : 'x'} label={exit.label} onclick={exit.onclick} />
		{/if}
		<h1 class="title">{title}</h1>
		{#if chips.length}
			<div class="chips">
				{#each chips.slice(0, 2) as chip (chip.status)}
					<StatusChip status={chip.status} text={chip.text} />
				{/each}
			</div>
		{/if}
	</div>
	{#if time}
		<div class="row time"><Icon name="timer" /><ProgressBar kind="time" value={time.value} max={time.max} text={time.label} /></div>
	{/if}
	{#if children}<div class="row">{@render children()}</div>{/if}
</header>

<style>
	.topbar {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2) var(--space-3);
		min-inline-size: 0;
		padding: var(--space-2) var(--space-4);
		background: var(--c-bg-2);
		color: var(--c-text);
	}
	/* Back or close, the title and the chips share one row (AF-26): both start small and grow to their own length, the
	   title first, and a chip wraps its own words; the title's free end keeps the chips at the far end. Only when even
	   that does not fit (a long title, a 320 px phone, big text) do the chips go to their own row, from the start, so
	   nothing scrolls sideways. */
	.line {
		display: flex;
		flex: 1 0 100%;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2) var(--space-3);
		min-inline-size: 0;
	}
	.title {
		flex: 2 1 9rem;
		min-inline-size: 0;
		max-inline-size: max-content;
		margin: 0;
		margin-inline-end: auto;
		font: 400 var(--text-lg) / var(--leading-tight) var(--font-display);
		text-wrap: balance;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.chips {
		display: flex;
		flex: 1 1 7rem;
		flex-wrap: wrap;
		gap: var(--space-2);
		min-inline-size: 0;
		max-inline-size: max-content;
	}
	.row {
		flex: 1 0 100%;
		min-inline-size: 0;
	}
	/* A bigger title from a tablet up; on a phone the smaller one leaves room for the chips (AF-15). */
	@media (min-width: 37.5em) {
		.title {
			font-size: var(--text-xl);
		}
	}
	/* In a timed exam the chips get their own row, so the bar keeps one layout as the time runs down, and a second
	   chip (such as camera off) shares that row by wrapping its own words. */
	.timed .chips {
		flex: 1 0 100%;
		max-inline-size: 100%;
	}
	.timed .chips > :global(.chip:not(.time-left, .last-minute)) {
		flex: 1 1 6rem;
		min-inline-size: 0;
		max-inline-size: max-content;
	}
	/* The clock in front tells the time bar from a progress bar that fills (SCR-56a). */
	.time {
		display: flex;
		align-items: center;
		gap: var(--space-2);
	}
	.time :global(.icon svg) {
		inline-size: 1.5rem;
		block-size: 1.5rem;
	}
</style>
