<script lang="ts" module>
	// Bao's approved art and use catalog, read in place from shared/animations/bao/ (CH-11A).
	import catalog from '#shared/animations/bao/catalog.json';

	// Every picture and sheet as a built file, so the service worker keeps them all for offline use, even the travel
	// sheets no screen draws yet (CH-11F).
	const files = import.meta.glob<string>('#shared/animations/bao/**/*.{svg,png}', {
		query: '?url',
		import: 'default',
		eager: true
	});
	const art = Object.fromEntries(
		Object.entries(files).map(([path, url]) => [path.slice(path.lastIndexOf('/bao/') + 5), url])
	);

	export type Body = keyof typeof catalog.assets.bodies;
	export type Face = keyof typeof catalog.assets.faces;
	export type Use = keyof typeof catalog.uses;
	const cues: Record<string, { blink?: string; travel?: string[] }> = catalog.cues;
</script>

<script lang="ts">
	// The character's slot: Bao's body and, beside a line, a 32 px portrait (design-system.md § Components; CH-11B).
	// The words around it always carry the instruction, so the whole slot is hidden from screen readers and every
	// screen works with it hidden (NFR-23; the gallery's character switch hides every [data-mascot] at once).
	// Hello, Hooray and Wait play once, and only when motion is welcome; reduced motion shows the still at once.
	type Props = {
		/** A still pose from the catalog's bodies, such as rest, look, hooray. */
		pose?: Body;
		/** A use from the catalog: its body, face and cue. A screen state picks it; it wins over pose. */
		use?: Use;
		/** A line of 12 words or fewer, in a speech bubble, with the use's portrait. */
		line?: string;
		small?: boolean;
	};
	let { pose = 'standing', use, line, small = false }: Props = $props();

	const chosen = $derived(use ? (catalog.uses[use] as { body: Body; face: Face; cue?: string }) : undefined);
	const body = $derived(chosen?.body ?? pose);
	const face = $derived(chosen?.face);
	const cue = $derived(chosen?.cue);
	const blink = $derived(cue ? (cues[cue]?.blink as Face | undefined) : undefined);
</script>

<div class="mascot {cue ?? ''}" class:small data-mascot={body} data-face={face} data-cue={cue} aria-hidden="true">
	<img class="body" src={art[catalog.assets.bodies[body]]} alt="" width="240" height="240" />
	{#if line}
		<p class="bubble">
			{#if face}
				<span class="portrait">
					<img src={art[catalog.assets.faces[face]]} alt="" width="32" height="32" />
					{#if blink}<img class="blink" src={art[catalog.assets.faces[blink]]} alt="" width="32" height="32" />{/if}
				</span>
			{/if}
			{line}
		</p>
	{/if}
</div>

<style>
	.mascot {
		display: flex;
		flex-wrap: wrap;
		align-items: flex-end;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	/* 96 px, and 48 px small: two of the sizes the art is drawn for (character note § Still files). */
	.body {
		flex: none;
		inline-size: 6rem;
		block-size: 6rem;
		transform-origin: 50% 100%;
	}
	.small .body {
		inline-size: 3rem;
		block-size: 3rem;
	}
	.bubble {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		flex: 1 1 8rem;
		min-inline-size: 0;
		max-inline-size: 16rem;
		margin: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-text);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.portrait {
		display: grid;
		flex: none;
		inline-size: 2rem;
		block-size: 2rem;
	}
	.portrait img {
		grid-area: 1 / 1;
		inline-size: 100%;
		block-size: 100%;
	}
	/* The Blink frame sits on the open eyes and stays hidden, so the still face is always what is left. */
	.blink {
		opacity: 0;
	}

	/* The first three cues (CH-11 plan): once each, and only when motion is welcome (NFR-27). */
	@media (prefers-reduced-motion: no-preference) {
		.hello-tilt .body {
			animation: tilt 900ms var(--ease-out);
		}
		.hello-tilt .blink {
			animation: blink 900ms step-end;
		}
		.hooray-hop .body {
			animation: hop 700ms var(--ease-out);
		}
		.wait-glance .body {
			animation: glance 1200ms var(--ease-out);
		}
	}
	/* Bao tilts his head toward the learner once, blinking for one brief frame. */
	@keyframes tilt {
		40% {
			rotate: -6deg;
		}
	}
	@keyframes blink {
		45% {
			opacity: 1;
		}
		60% {
			opacity: 0;
		}
	}
	/* Bao hops once and lands on both feet. */
	@keyframes hop {
		45% {
			translate: 0 -0.75rem;
		}
	}
	/* Bao glances up and settles. */
	@keyframes glance {
		30%,
		60% {
			translate: 0 -0.25rem;
			rotate: 2deg;
		}
	}
</style>
