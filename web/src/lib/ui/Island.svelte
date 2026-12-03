<script lang="ts" module>
	// The 5 marks of FR-24, each an icon and words (design-system.md § Components: marks).
	const MARKS = {
		locked: 'lock',
		'not-started': 'circle',
		'in-progress': 'circle-dot',
		completed: 'circle-check',
		mastered: 'star'
	} as const;
	export type IslandStatus = keyof typeof MARKS;
</script>

<script lang="ts">
	// One lesson's island on the map: one real button, in lesson order. The art is decoration; the name, the mark and
	// what opens a locked island are real text. Only the palm, the flag and the mist move; the button and label never do.
	import type { Snippet } from 'svelte';
	import Mascot from './Mascot.svelte';
	import Icon from './Icon.svelte';
	import StatusChip from './StatusChip.svelte';
	import { visibleMotion } from './Sea.svelte';
	import { mapFile } from './map.ts';

	type Props = {
		status: IslandStatus;
		/** The mark's words: "Locked", "In progress". */
		word: string;
		/** The step: "Lesson 1 · A to E". */
		name: string;
		/** The art, by its manifest name: `islandArt(course, lesson)`, "challenge.svg" or "final-quest.svg". */
		art: string;
		/** On a locked island: what opens it. */
		opens?: string;
		/** The words "Next": this is your next island. */
		next?: string;
		/** "Needs internet once": the step is not on this device yet. */
		needsInternet?: string;
		/** A swaying palm or flag beside the island's own art. */
		prop?: 'palm' | 'flag';
		/** Bao stands on the island. */
		bao?: boolean;
		/** Bao with a line, on the island's shore above its label (the screen picks his use; IM-9). */
		guide?: Snippet;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onopen?: () => void;
	};
	let { status, word, name, art, opens, next, needsInternet, prop, bao = false, guide, look, onopen }: Props = $props();
	const locked = $derived(status === 'locked');
</script>

<button
	type="button"
	class="island {status} {look ? `is-${look}` : ''}"
	aria-current={next ? 'step' : undefined}
	aria-disabled={locked ? 'true' : undefined}
	onclick={locked ? undefined : onopen}
	use:visibleMotion
>
	<span class="scene" aria-hidden="true">
		<img class="land" src={mapFile(art)} alt="" />
		{#if prop}<img class="prop {prop}" src={mapFile(`${prop}.svg`)} alt="" />{/if}
		{#if bao}<span class="bao"><Mascot small /></span>{/if}
		{#if locked}<img class="mist" src={mapFile('mist.svg')} alt="" />{/if}
	</span>
	{#if guide}<span class="guide">{@render guide()}</span>{/if}
	<span class="label" data-instruction>
		{#if next}<span class="here"><Icon name="arrow-right" />{next}</span>{/if}
		<strong class="name">{name}</strong>
		<span class="mark" data-status={status}><Icon name={MARKS[status]} />{word}</span>
		{#if locked && opens}<span class="opens">{opens}</span>{/if}
		{#if needsInternet}<StatusChip status="needs-internet" text={needsInternet} />{/if}
	</span>
</button>

<style>
	.island {
		display: grid;
		justify-items: center;
		align-content: start;
		gap: var(--space-1);
		inline-size: min(100%, 17rem);
		min-inline-size: 0;
		padding: var(--space-1);
		border: 0;
		border-radius: var(--radius-lg);
		background: none;
		color: var(--c-text);
		font: inherit;
		text-align: center;
		cursor: pointer;
	}
	.scene { display: block; position: relative; inline-size: 100%; pointer-events: none; }
	.land { display: block; inline-size: 100%; block-size: auto; }
	.prop { position: absolute; }
	.palm { inline-size: 22%; inset-inline-end: 2%; inset-block-end: 28%; transform-origin: 19% 95%; }
	.flag { inline-size: 12%; inset-inline-start: 28%; inset-block-end: 38%; transform-origin: 23% 95%; }
	.bao { position: absolute; inset-block-end: 22%; inset-inline-start: 44%; }
	.mist { position: absolute; inline-size: 104%; inset-inline-start: -2%; inset-block-end: 14%; opacity: .9; }
	.locked :is(.land, .prop) { filter: saturate(.25); }
	/* Bao's feet on the shore, his line beside him; in the flow, so a long line pushes the label down, never under it. */
	.guide { position: relative; display: block; box-sizing: border-box; inline-size: 100%; padding-inline: 10% 4%; margin-block-start: -2.5rem; }
	/* Opened at your next island (IM-9), clear of the tabs that sit on top of the page's end. */
	.island[aria-current='step'] { scroll-margin-block: 6rem; }

	.label {
		display: grid;
		justify-items: center;
		gap: .2em;
		max-inline-size: 100%;
		padding: var(--space-2) var(--space-3);
		border: 2px solid var(--c-text);
		border-radius: var(--radius-md);
		background: var(--c-bg);
		box-shadow: 0 3px var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	/* The lesson name is the main line (audit L492, L375: 14 px or more); the mark is a small chip under it. */
	.name { font: 400 var(--text-lg) / var(--leading-tight) var(--font-display); text-wrap: balance; }
	.mark {
		display: inline-flex;
		align-items: center;
		gap: .35em;
		padding: 0 .6em;
		border: 2px solid transparent;
		border-radius: var(--radius-pill);
		font-size: var(--text-sm);
		font-weight: var(--weight-strong);
	}
	.mark[data-status='completed'] { background: var(--c-right-fill); border-color: var(--c-text); }
	/* Mastered: a sun chip with a dark edge, so it never looks like In progress in grey (audit L374). */
	.mark[data-status='mastered'] { background: var(--c-action); border-color: var(--c-text); box-shadow: 0 0 0 2px var(--c-action-press); }
	.opens { color: var(--c-text-2); font-size: var(--text-sm); }
	.here {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		padding: 0 var(--space-2);
		border-radius: var(--radius-pill);
		background: var(--c-primary);
		color: var(--c-on-primary);
		font: 400 var(--text-md) / var(--leading-tight) var(--font-display);
	}
	.island[aria-current='step'] .label { outline: .25rem solid var(--c-primary); outline-offset: .1875rem; }
	.locked .label { border-style: dashed; background: var(--c-locked); box-shadow: none; }
	.locked .mark, .locked .opens { color: var(--c-on-locked); }
	.locked { cursor: default; }

	/* Rest, hover, focus and pressed each show in a picture (audit L373): sun, a deeper edge, a ring, teal. */
	.island:not(.locked):is(:hover, .is-hover) .label { background: var(--c-action); box-shadow: 0 6px var(--c-text); }
	.island:not(.locked):is(:active, .is-pressed) .label {
		background: var(--c-primary);
		color: var(--c-on-primary);
		box-shadow: inset 0 3px var(--c-primary-press);
	}
	.island:not(.locked):is(:active, .is-pressed) .here { background: var(--c-on-primary); color: var(--c-primary); }
	/* The ring sits between two sand bands, so it shows on light and deep water alike (audit § 5). */
	.island:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
		box-shadow: 0 0 0 var(--focus-gap) var(--c-bg), 0 0 0 calc(var(--focus-gap) + var(--focus-ring) + 3px) var(--c-bg);
	}

	@media (prefers-reduced-motion: no-preference) {
		:global([data-motion='on']) .island:global([data-moving]) .palm { animation: sway 5s ease-in-out infinite alternate; }
		:global([data-motion='on']) .island:global([data-moving]) .flag { animation: sway 4s ease-in-out infinite alternate; }
		:global([data-motion='on']) .island:global([data-moving]) .mist { animation: drift 10s ease-in-out infinite alternate; }
	}
	@keyframes sway { from { rotate: -2.5deg; } to { rotate: 2.5deg; } }
	@keyframes drift { to { translate: 3% 0; opacity: .7; } }
</style>
