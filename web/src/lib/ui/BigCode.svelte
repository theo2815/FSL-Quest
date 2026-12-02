<script lang="ts">
	// The class code (FR-72, FR-73): large, letters spaced so each one can be read out. Off is struck through and said
	// in words, never by colour alone (NFR-26). With `label` it stands in its own box, with "Copy code" and other buttons.
	import type { Snippet } from 'svelte';
	import Button from './Button.svelte';
	import InlineStatus from './InlineStatus.svelte';

	type Props = {
		code: string;
		/** The box's title, such as "Class code". Leave it out inside a sheet that has its own title. */
		label?: string;
		/** The code is off: nobody new can join. */
		off?: boolean;
		/** The state in words, such as "Code on. New students can join." It must be given when the code is off. */
		state?: string;
		/** The words of the copy button, such as "Copy code". Leave it out for no copy button. Hidden while the code is off,
		    so nobody hands out a code that cannot be used (AF-9). */
		copy?: string;
		oncopy?: () => void;
		/** More buttons beside "Copy code", such as "Code tools". */
		children?: Snippet;
	};
	let { code, label, off = false, state, copy, oncopy, children }: Props = $props();
	const id = $props.id();
</script>

{#snippet inside()}
	<p class="code" class:off>{code}</p>
	{#if state}
		<InlineStatus icon={off ? 'lock' : 'lock-open'} status={off ? 'code-off' : 'code-on'} text={state} />
	{/if}
	{#if (copy && !off) || children}
		<div class="actions">
			{#if copy && !off}<Button icon="copy" label={copy} onclick={oncopy} />{/if}
			{@render children?.()}
		</div>
	{/if}
{/snippet}

{#if label}
	<section class="box" aria-labelledby={id}>
		<h3 class="label" {id}>{label}</h3>
		{@render inside()}
	</section>
{:else}
	<div class="bare">{@render inside()}</div>
{/if}

<style>
	.box,
	.bare {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		justify-items: start;
		gap: var(--space-3);
		box-sizing: border-box;
		inline-size: 100%; /* a size container has no width of its own content */
		min-inline-size: 0;
		color: var(--c-text);
		container-type: inline-size;
	}
	.box {
		padding: var(--space-4);
		border: 0.1875rem solid var(--c-primary);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
	}
	.label {
		margin: 0;
		font: var(--weight-strong) var(--text-md) / var(--leading-tight) var(--font-body);
		color: var(--c-text-2);
	}
	.code {
		max-inline-size: 100%;
		margin: 0;
		/* Up to the reward size, but small enough that the 6 letters stay on one line in a narrow box (UB-14). */
		font: 400 min(var(--text-3xl), 13cqi) / var(--leading-tight) var(--font-display);
		letter-spacing: 0.15em;
		font-variant-numeric: tabular-nums;
		overflow-wrap: anywhere;
	}
	.off {
		color: var(--c-text-2);
		text-decoration: line-through 0.15em;
	}
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-3);
		inline-size: 100%;
	}
	/* As in ActionRow: full width on a phone, side by side up to 24rem each when there is room (AF-9). The class is
	   doubled to beat Button's own max-inline-size in any CSS order. */
	.actions.actions > :global(*) {
		flex: 1 1 14rem;
		max-inline-size: 24rem;
	}
</style>
