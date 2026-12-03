<script lang="ts" module>
	// Bao's approved art and use catalog, read in place from shared/animations/bao/ (CH-11A).
	import catalog from '#shared/animations/bao/catalog.json';
	import walkCycle from '#shared/animations/bao/walk/bao-walk.json';
	import swimCycle from '#shared/animations/bao/swim/bao-swim.json';

	// Every picture and sheet as a built file, so the service worker keeps them all for offline use.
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
	// A sheet's frames play at the speed its cycle file gives (CH-14, CH-15).
	const cycle = (c: { frames: number; fps: number }) => `${c.frames / c.fps}s`;
</script>

<script lang="ts">
	// The character's slot: Bao's body and, beside a line, a 32 px portrait (design-system.md § Components; CH-11B).
	// The words around it always carry the instruction, so the whole slot is hidden from screen readers and every
	// screen works with it hidden (NFR-23; the gallery's character switch hides every [data-mascot] at once).
	// Hello, Hooray and Wait play once, and only when motion is welcome; reduced motion shows the still at once.
	// The completion crossing (CH-11F): a proud hop on this island, then walk, swim, walk to the next one, where the
	// line turns into the welcome. Skip crossing, reduced motion (also switched on midway) and a revisit land him there.
	import { onMount, untrack } from 'svelte';
	import Button from './Button.svelte';

	type Props = {
		/** A still pose from the catalog's bodies, such as rest, look, hooray. */
		pose?: Body;
		/** A use from the catalog: its body, face and cue. A screen state picks it; it wins over pose. */
		use?: Use;
		/** A line of 12 words or fewer, in a speech bubble, with the use's portrait. */
		line?: string;
		small?: boolean;
		/** With a use whose cue travels (lesson-completed) and a next island: the welcome there, the words of the
		 * Skip crossing control, and whether the crossing already played for this completion (a revisit). */
		crossing?: { arrival: string; skip: string; arrived?: boolean };
		/** The use's portrait in the bubble. An empty state leaves it out: Bao stands right beside it (AF-18). */
		portrait?: boolean;
	};
	let { pose = 'standing', use, line, small = false, crossing, portrait = true }: Props = $props();

	const chosen = $derived(use ? (catalog.uses[use] as { body: Body; face: Face; cue?: string }) : undefined);
	const body = $derived(chosen?.body ?? pose);
	const face = $derived(chosen?.face);
	const cue = $derived(chosen?.cue);
	const blink = $derived(cue ? (cues[cue]?.blink as Face | undefined) : undefined);

	// still: the first paint, the same on the server and in the browser. Then hop and cross with motion, or away.
	let phase = $state<'still' | 'hop' | 'cross' | 'away'>(untrack(() => crossing?.arrived) ? 'away' : 'still');
	const moving = $derived(phase === 'hop' || phase === 'cross');
	let root = $state<HTMLElement>();
	onMount(() => {
		if (!crossing) return;
		const motion = matchMedia('(prefers-reduced-motion: no-preference)');
		if (phase === 'still') phase = motion.matches ? 'hop' : 'away';
		const land = () => (phase = 'away');
		motion.addEventListener('change', land);
		return () => motion.removeEventListener('change', land);
	});
	// The hop ends on the standing Bao, the crossing on the route itself; the sheets' own steps are ignored.
	function ended(e: AnimationEvent) {
		if (phase === 'hop' && (e.target as Element).classList.contains('standing')) phase = 'cross';
		else if (phase === 'cross' && e.target === e.currentTarget) phase = 'away';
	}
	// The bubble's tail points at Bao's middle: from its side when it sits beside him, from its top once the line
	// wraps below him. Which one only the layout knows, so it is measured at once and whenever the slot changes size.
	let still = $state<HTMLElement>();
	let bao = $state<HTMLElement>();
	let bubble = $state<HTMLElement>();
	let tail = $state({ up: false, x: 0, y: 0 });
	$effect(() => {
		if (!still || !bao || !bubble) return;
		// Layout offsets, not the drawn box: the tilt and the hop move Bao, never where the bubble sits.
		const measure = () => {
			const [b, me] = [bao!, bubble!];
			tail = {
				up: me.offsetTop >= b.offsetTop + b.offsetHeight - 1,
				x: b.offsetLeft + b.offsetWidth / 2 - me.offsetLeft - me.clientLeft,
				y: b.offsetTop + b.offsetHeight / 2 - me.offsetTop - me.clientTop
			};
		};
		measure();
		const seen = new ResizeObserver(measure);
		for (const el of [still, bao, bubble]) seen.observe(el);
		return () => seen.disconnect();
	});
	// The Skip control leaves with the crossing, so keyboard focus goes on to the next control after Bao.
	function skip() {
		const next = [...document.querySelectorAll<HTMLElement>('button:not(:disabled), a[href]')].find(
			(el) => !root!.contains(el) && root!.compareDocumentPosition(el) & Node.DOCUMENT_POSITION_FOLLOWING
		);
		phase = 'away';
		next?.focus();
	}
</script>

{#if crossing && use}
	{@const arrival = catalog.uses['lesson-arrival'] as { face: Face }}
	{@const here = phase === 'away' ? arrival.face : face!}
	<div
		class="mascot crossing"
		bind:this={root}
		data-mascot={body}
		data-face={here}
		data-cue={moving ? cue : undefined}
		data-phase={phase}
		style:--walk={cycle(walkCycle)}
		style:--swim={cycle(swimCycle)}
		style:--walk-frames={walkCycle.frames}
		style:--swim-frames={swimCycle.frames}
	>
		<p class="bubble" aria-hidden="true">
			<span class="portrait"><img src={art[catalog.assets.faces[here]]} alt="" width="32" height="32" /></span>
			{phase === 'away' ? crossing.arrival : line}
		</p>
		<div class="scene" aria-hidden="true">
			<div class="route" onanimationend={ended}>
				<img class="traveler standing" src={art[catalog.assets.bodies[body]]} alt="" width="240" height="240" />
				<span class="traveler window walker" style:background-image="url({art[catalog.assets.travel.walk.sheet]})"></span>
				<span class="traveler window swimmer" style:background-image="url({art[catalog.assets.travel.swim.sheet]})"></span>
				<img class="traveler waterline" src={art[catalog.assets.travel.swim.waterline]} alt="" />
			</div>
		</div>
		{#if phase !== 'away'}<Button kind="quiet" label={crossing.skip} onclick={skip} />{/if}
	</div>
{:else}

<div
	class="mascot {cue ?? ''}"
	class:small
	class:up={tail.up}
	style:--tail-x="{tail.x}px"
	style:--tail-y="{tail.y}px"
	bind:this={still}
	data-mascot={body}
	data-face={face}
	data-cue={cue}
	aria-hidden="true"
>
	<img class="body" bind:this={bao} src={art[catalog.assets.bodies[body]]} alt="" width="240" height="240" />
	{#if line}
		<p class="bubble" bind:this={bubble}>
			{#if face && portrait}
				<span class="portrait">
					<img src={art[catalog.assets.faces[face]]} alt="" width="32" height="32" />
					{#if blink}<img class="blink" src={art[catalog.assets.faces[blink]]} alt="" width="32" height="32" />{/if}
				</span>
			{/if}
			{line}
		</p>
	{/if}
</div>
{/if}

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
		position: relative;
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
	/* The tail: a turned square with two edges drawn, the bubble's own edge and fill (audit L193, L228). */
	.bubble::before {
		content: '';
		position: absolute;
		inset-block-start: clamp(var(--space-3), var(--tail-y) - 0.375rem, 100% - var(--space-3) - 0.75rem);
		inset-inline-start: -0.4375rem;
		inline-size: 0.75rem;
		block-size: 0.75rem;
		border: solid var(--c-text);
		border-width: 0 0 0.125rem 0.125rem;
		background: var(--c-surface);
		rotate: 45deg;
	}
	/* Wrapped under Bao: the tail goes up from the top edge, under his middle, kept on the bubble's straight edge. */
	.up .bubble::before {
		inset-block-start: -0.4375rem;
		inset-inline-start: clamp(var(--space-3), var(--tail-x) - 0.375rem, 100% - var(--space-3) - 0.75rem);
		rotate: 135deg;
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

	/* The lesson island (CH-11F; the approved preview, _journal/2026-12-01-bao-completion-hop): Bao stands on this
	   island on the left, the next one is on the right, the sea between. Decoration only, under no words. */
	.crossing {
		--bao: 6rem;
		flex-direction: column;
		align-items: center;
		inline-size: 22rem;
		max-inline-size: 100%;
	}
	.crossing .bubble {
		flex: none;
		align-self: stretch;
		max-inline-size: none;
	}
	/* Above the lesson island the tail points down at Bao: over this island, then over the next one once he is there. */
	.crossing .bubble::before {
		inset-block: auto -0.4375rem;
		inset-inline-start: calc(max(15%, var(--bao) / 2) - 0.375rem);
		rotate: -45deg;
	}
	[data-phase='away'] .bubble::before {
		inset-inline-start: calc(100% - max(15%, var(--bao) / 2) - 0.375rem);
	}
	/* While he crosses the sea it points at no island. */
	[data-phase='cross'] .bubble::before {
		display: none;
	}
	/* Nothing hangs outside the scene except the swim frames' empty lower edge, which the rounded clip trims. */
	.scene {
		container-type: inline-size;
		position: relative;
		align-self: stretch;
		block-size: calc(var(--bao) + 3.25rem);
		border-radius: var(--radius-md);
		clip-path: inset(0 round var(--radius-md));
		background: linear-gradient(to top, var(--c-sea-deep) 2.25rem, var(--c-surface) 2.25rem);
		pointer-events: none;
	}
	/* The two islands. */
	.scene::before,
	.scene::after {
		content: '';
		position: absolute;
		inset-block-end: 0;
		inline-size: 32%;
		block-size: 3rem;
		border-radius: 50% 50% 0 0 / 100% 100% 0 0;
		background: var(--c-bg-2);
	}
	.scene::before {
		inset-inline-start: -1%;
	}
	.scene::after {
		inset-inline-end: -1%;
	}
	/* Bao's feet are on a point: this island at 15% (or half his width from the edge), then the same distance from
	   the other edge once on the next island. */
	.route {
		--trip: calc(100cqi - 2 * max(15cqi, var(--bao) / 2));
		position: absolute;
		z-index: 1;
		inset-block-end: 2.75rem;
		inset-inline-start: max(15%, var(--bao) / 2);
		inline-size: 0;
		block-size: 0;
	}
	[data-phase='away'] .route {
		translate: var(--trip) 0;
	}
	.traveler {
		position: absolute;
		inset-inline-end: 0;
		inset-block-end: 0;
		inline-size: var(--bao);
		block-size: var(--bao);
		translate: 50% 9%;
	}
	/* A window on the sheet: one frame wide, the sheet as its background, stepped frame by frame. */
	.window,
	.waterline {
		display: none;
	}
	.window {
		background-size: auto 100%;
		background-repeat: no-repeat;
	}
	/* The swim frames draw Bao between 32 % and 70 % of their height: the sea reaches his middle. */
	.swimmer {
		translate: 50% 58%;
	}
	.waterline {
		block-size: auto;
		translate: 50% 70%;
	}

	/* Motion only when welcome. Without it the still shows, and the phase goes straight to away. */
	@media (prefers-reduced-motion: no-preference) {
		[data-phase='hop'] .standing {
			animation: proud-hop 380ms ease-in-out;
		}
		[data-phase='cross'] .route {
			animation: cross 2.6s linear;
		}
		[data-phase='cross'] .standing {
			display: none;
		}
		[data-phase='cross'] :is(.walker, .swimmer, .waterline) {
			display: block;
		}
		[data-phase='cross'] .waterline {
			animation: wet 2.6s step-end;
		}
		[data-phase='cross'] .walker {
			--frames: var(--walk-frames);
			animation:
				dry 2.6s step-end,
				frames var(--walk) steps(var(--walk-frames), end) infinite;
		}
		[data-phase='cross'] .swimmer {
			--frames: var(--swim-frames);
			animation:
				wet 2.6s step-end,
				frames var(--swim) steps(var(--swim-frames), end) infinite;
		}
	}
	/* Bao crouches, rises once and lands on both feet. */
	@keyframes proud-hop {
		15%,
		86% {
			scale: 1.03 0.95;
		}
		50% {
			translate: 50% -7%;
		}
	}
	@keyframes cross {
		to {
			translate: var(--trip) 0;
		}
	}
	/* Walk on the first beach, swim from 21 % to 80 % of the way, walk up the next beach. */
	@keyframes dry {
		0%,
		80%,
		100% {
			visibility: visible;
		}
		21% {
			visibility: hidden;
		}
	}
	@keyframes wet {
		0%,
		80%,
		100% {
			visibility: hidden;
		}
		21% {
			visibility: visible;
		}
	}
	/* With the sheet frames wide, 0 % shows the first frame and 100 % the last, so the cycle runs past it by one. */
	@keyframes frames {
		to {
			background-position-x: calc(100% * var(--frames) / (var(--frames) - 1));
		}
	}
</style>
