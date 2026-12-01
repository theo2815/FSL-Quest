<script lang="ts">
	// The three parts of a lesson in order: Learn, Quick Quiz, Sign Check (FR-26). The part now has an outline and bold
	// words; a done part shows a check and says it is done; a part to do is plain.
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
			<span>{part.label}</span>
			{#if status === 'done'}<span class="hidden">({done})</span>{/if}
		</li>
	{/each}
</ol>

<style>
	.parts {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-1) var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	li {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		min-inline-size: 0;
		padding: var(--space-1) var(--space-2);
		border-radius: var(--radius-pill);
		overflow-wrap: anywhere;
	}
	li[data-status='now'] {
		outline: 0.1875rem solid var(--c-primary);
		background: var(--c-surface);
		color: var(--c-text);
		font-weight: var(--weight-strong);
	}
	li[data-status='done'] {
		color: var(--c-text);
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
