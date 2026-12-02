<script lang="ts">
	// How far along: the words first ("Sign 2 of 5", "40% finished"), the bar only repeats them.
	// Course progress may show a percent (FR-65); a Sign Check never does (FR-52). The time-left bar of a timed exam
	// sits under the countdown chip (FR-98), so its words are its name only.
	type Props = {
		value: number;
		max: number;
		text: string;
		/** count: a count line above the bar; time: a bar named by `text`, the chip above it shows the time. */
		kind?: 'count' | 'time';
	};
	let { value, max, text, kind = 'count' }: Props = $props();
	const id = $props.id();
	// A short count ("Sign 2 of 5") gets one segment per step; a percent (max 100) stays one smooth bar.
	const steps = $derived(kind === 'count' && max > 1 && max <= 20 ? max : 0);
</script>

{#if kind === 'time'}
	<progress {max} {value} aria-label={text}></progress>
{:else}
	<div class="count">
		<span {id}>{text}</span>
		<progress class:steps={steps > 0} style:--steps={steps || null} {max} {value} aria-labelledby={id}></progress>
	</div>
{/if}

<style>
	.count {
		display: grid;
		gap: var(--space-1);
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0;
		color: var(--c-text);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
	}
	/* Still the browser's own bar, so it stays a real progress bar (Modern Web Guidance: progress), drawn 12 px tall:
	   the browser's own look is a thin line inside its box. The edge keeps the empty part visible on sand. */
	progress {
		appearance: none;
		display: block;
		box-sizing: border-box;
		inline-size: 100%;
		block-size: 0.75rem;
		border: 0;
		border-radius: var(--radius-pill);
		overflow: hidden;
		background: var(--c-locked);
		box-shadow: inset 0 0 0 0.0625rem var(--c-locked-edge);
	}
	progress::-webkit-progress-bar {
		background: transparent;
	}
	progress::-webkit-progress-value {
		border-radius: var(--radius-pill);
		background: var(--c-primary);
	}
	progress::-moz-progress-bar {
		border-radius: var(--radius-pill);
		background: var(--c-primary);
	}
	/* The segments are cut out of the bar, so the page shows through the gaps on any background. The mask is one gap
	   wider than the bar, so the last segment ends at the bar's end. */
	.steps {
		--gap: 0.1875rem;
		mask: repeating-linear-gradient(
				to right,
				var(--c-text) 0 calc(100% / var(--steps) - var(--gap)),
				transparent 0 calc(100% / var(--steps))
			)
			0 0 / calc(100% + var(--gap)) 100%; /* only the mask's alpha counts */
	}
	/* A contrast theme drops backgrounds and shadows, which would leave one flat block: there the bar takes the
	   theme's own colours, an edge and a highlighted fill. */
	@media (forced-colors: active) {
		progress {
			forced-color-adjust: none;
			border: 0.0625rem solid CanvasText;
			background: Canvas;
		}
		progress::-webkit-progress-value {
			background: Highlight;
		}
		progress::-moz-progress-bar {
			background: Highlight;
		}
	}
	/* Two rules: a browser drops a whole rule that names another browser's part. */
	.steps::-webkit-progress-value {
		border-radius: 0;
	}
	.steps::-moz-progress-bar {
		border-radius: 0;
	}
</style>
