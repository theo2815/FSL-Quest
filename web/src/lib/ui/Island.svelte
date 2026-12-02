<script lang="ts">
	import Mascot from './Mascot.svelte';
	import Icon from './Icon.svelte';
	import { visibleMotion } from './Sea.svelte';
	import cay from '#shared/animations/map/island-open.svg?url';
	import palm from '#shared/animations/map/palm.svg?url';
	import mist from '#shared/animations/map/mist.svg?url';

	let { name, word, opens, bao = false, onclick }: {
		name: string; word: string; opens?: string; bao?: boolean; onclick?: () => void;
	} = $props();
</script>

<button type="button" class="island" disabled={!!opens} {onclick} use:visibleMotion>
	<span class="scene" aria-hidden="true">
		<img class="land" src={cay} alt="" />
		<img class="palm" src={palm} alt="" />
		{#if bao}<span class="bao"><Mascot small /></span>{/if}
		{#if opens}<img class="mist" src={mist} alt="" />{/if}
	</span>
	<span class="label" data-instruction>
		<strong>{name}</strong>
		<span class="mark" data-status={opens ? 'locked' : 'not-started'}><Icon name={opens ? 'lock' : 'circle'} />{word}</span>
		{#if opens}<span>{opens}</span>{/if}
	</span>
</button>

<style>
	.island { display: grid; justify-items: center; inline-size: min(100%, 22rem); min-inline-size: 0; margin: auto;
		background: none; border: 0; border-radius: var(--radius-lg); padding: 6px; font: inherit; color: var(--c-text); cursor: pointer; }
	.scene { display: block; position: relative; width: 100%; aspect-ratio: 265/217; pointer-events: none; }
	.land { display: block; width: 100%; }
	.palm { position: absolute; width: 21%; bottom: 30%; left: 72%; transform-origin: 19% 95%; }
	.bao { position: absolute; bottom: 17%; left: 52%; }
	.mist { position: absolute; width: 100%; left: 0; bottom: 18%; opacity: .88; }
	.island:disabled { cursor: default; }
	.island:disabled :is(.land,.palm) { filter: saturate(.22); }
	.label { display: grid; justify-items: center; gap: .2em; padding: .55em 1em; background: var(--c-bg);
		border: 2px solid var(--c-text); border-radius: var(--radius-md); box-shadow: 0 3px var(--c-text);
		max-width: 100%; overflow-wrap: anywhere; font-size: var(--text-sm); }
	strong { font: 700 var(--text-lg)/1.15 var(--font-display); }
	.mark { display: inline-flex; align-items: center; gap: .4em; }
	.island:enabled:hover .label { background: var(--c-action); box-shadow: 0 5px var(--c-text); }
	.island:focus-visible { outline: var(--focus-ring) solid var(--c-focus); outline-offset: var(--focus-gap); }
	.island:enabled:active .label { background: var(--c-primary); color: var(--c-on-primary); box-shadow: inset 0 2px var(--c-primary-press); }
	@media (prefers-reduced-motion: no-preference) {
		:global([data-moving]) .palm { animation: sway 5s ease-in-out infinite alternate; animation-play-state: var(--map-play, running); }
		:global([data-moving]) .mist { animation: drift 10s ease-in-out infinite alternate; animation-play-state: var(--map-play, running); }
	}
	@keyframes sway { from { transform: rotate(-2deg); } to { transform: rotate(2deg); } }
	@keyframes drift { to { transform: translateX(3%); opacity: .7; } }
</style>
