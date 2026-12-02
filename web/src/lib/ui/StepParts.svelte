<script lang="ts">
	// The three parts of a lesson in order: Learn, Quick Quiz, Sign Check (FR-26). One row of 48 px pills in every
	// language: the part now shows its icon and word in a bold ring; a done part is a filled pill with a check; a part to
	// do is an outline with its icon. Only the part now shows its word, so "Sign Check" never falls to a second row;
	// every part keeps its word as its name for a screen reader.
	import Icon from './Icon.svelte';

	type Props = {
		/** The list's name, such as "Lesson parts". */
		label: string;
		parts: { label: string; icon: string }[];
		/** The index of the part now: the parts before it are done. */
		now: number;
		/** The word a screen reader hears after a done part, such as "Completed". */
		done: string;
	};
	let { label, parts, now, done }: Props = $props();
</script>

<ol class="parts" aria-label={label}>
	{#each parts as part, i (part.label)}
		{@const status = i < now ? 'done' : i === now ? 'now' : 'to-do'}
		<li data-status={status} aria-current={status === 'now' ? 'step' : undefined}>
			<Icon name={status === 'done' ? 'check' : part.icon} />
			<span class={status === 'now' ? '' : 'hidden'}>{part.label}</span>
			{#if status === 'done'}<span class="hidden">({done})</span>{/if}
		</li>
	{/each}
</ol>

<style>
	.parts {
		display: flex;
		flex-wrap: wrap; /* never at the default text size; only at large text, where three pills pass 320 px */
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	li {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		gap: var(--space-1);
		flex: none;
		box-sizing: border-box;
		min-inline-size: var(--tap-min);
		min-block-size: var(--tap-min);
		padding: var(--space-1) var(--space-3);
		border: 0.125rem solid transparent;
		border-radius: var(--radius-pill);
		overflow-wrap: anywhere;
	}
	li[data-status='now'] {
		flex: 0 1 auto;
		min-inline-size: 0;
		outline: 0.1875rem solid var(--c-primary);
		outline-offset: -0.125rem;
		background: var(--c-surface);
		color: var(--c-text);
		font-weight: var(--weight-strong);
	}
	li[data-status='done'] {
		background: var(--c-surface);
		color: var(--c-text);
	}
	li[data-status='to-do'] {
		border-color: var(--c-locked-edge);
	}
	.hidden {
		position: absolute;
		inline-size: 1px;
		block-size: 1px;
		overflow: hidden;
		clip-path: inset(50%);
		white-space: nowrap;
	}
</style>
