<script lang="ts">
	// Signs in a row in a Challenge item (SCR-27; FR-34): the signs in order, each with its own mark (an icon and words),
	// because each sign is checked on its own. Drawn on one screen only, so it stays in this feature, made of ui pieces.
	import { t } from '#lib/data/text.svelte.ts';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import type { RowSign } from './main.ts';

	let { row }: { row: RowSign[] } = $props();

	const MARKS = {
		passed: { icon: 'circle-check', tone: 'right', text: 'mark.passed' },
		now: { icon: 'circle-dot', tone: 'plain', text: 'mark.now' },
		'up-next': { icon: 'circle', tone: 'plain', text: 'mark.upnext' }
	} as const;
</script>

<ol aria-label={t('s27.chain', { n: row.length })}>
	{#each row as item, i (i)}
		{@const mark = MARKS[item.mark]}
		<li class:now={item.mark === 'now'} aria-current={item.mark === 'now' ? 'step' : undefined}>
			<span class="sign">{t(item.sign)}</span>
			<InlineStatus inline icon={mark.icon} tone={mark.tone} status={item.mark} text={t(mark.text)} />
		</li>
	{/each}
</ol>

<style>
	/* One row per sign, in order: the sign, then its mark; the mark goes under the sign when there is no room. */
	ol {
		display: grid;
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	li {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-1) var(--space-3);
		padding: var(--space-2) var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
	}
	li.now {
		border-color: var(--c-primary);
		box-shadow: var(--shadow-card);
	}
	.sign {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
