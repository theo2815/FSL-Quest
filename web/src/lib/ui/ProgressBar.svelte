<script lang="ts">
	// How far along: the words first ("Sign 2 of 5", "40% finished"), the bar only repeats them.
	// Course progress may show a percent (FR-65); a Sign Check never does (FR-52). The time-left bar of a timed exam
	// sits under the countdown chip (FR-98), so its words are its name only.
	type Props = {
		value: number;
		max: number;
		text: string;
		/** count: a count line above the bar; time: a thin bar named by `text`, the chip beside it shows the time. */
		kind?: 'count' | 'time';
	};
	let { value, max, text, kind = 'count' }: Props = $props();
	const id = $props.id();
</script>

{#if kind === 'time'}
	<progress class="time" {max} {value} aria-label={text}></progress>
{:else}
	<div class="count">
		<span {id}>{text}</span>
		<progress {max} {value} aria-labelledby={id}></progress>
	</div>
{/if}

<style>
	.count {
		display: grid;
		gap: var(--space-1);
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
	}
	/* The browser's own bar, only tinted, so it stays a real progress bar (Modern Web Guidance: progress). */
	progress {
		inline-size: 100%;
		accent-color: var(--c-primary);
	}
	.time {
		display: block;
		block-size: 0.5rem;
	}
</style>
