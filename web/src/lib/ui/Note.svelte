<script lang="ts" module>
	// Each kind's icon and the state it shows, if any (a note with a state reads without colour: an icon and words).
	const KINDS = {
		plain: { icon: 'info', status: undefined },
		mistake: { icon: 'triangle-exclamation-point', status: 'miss' }, // FR-27: the common mistake
		right: { icon: 'circle-check', status: 'right' },
		teacher: { icon: 'graduation-cap', status: undefined }, // FR-84: the teacher's note, as typed (FR-20)
		private: { icon: 'shield-check', status: 'private' }, // FR-115, RA 10173: the personal-data reminder
		under18: { icon: 'info', status: undefined } // SCR-03: the under-18 line
	} as const;
	export type NoteKind = keyof typeof KINDS;
	/** Every kind, for the gallery. */
	export const NOTE_KINDS = Object.keys(KINDS) as NoteKind[];
</script>

<script lang="ts">
	// A side note beside the main words: a common mistake, a right answer, the teacher's note, a reminder.
	import Icon from './Icon.svelte';

	/** head: a bold start ("Common mistake:"), or the teacher's note's heading. A teacher's text shows as typed. */
	let { kind = 'plain', text, head }: { kind?: NoteKind; text: string; head?: string } = $props();
	const mark = $derived(KINDS[kind]);
</script>

{#if kind === 'teacher'}
	<div class="note teacher">
		<p class="head"><Icon name={mark.icon} /><span>{head}</span></p>
		<p class="typed">{text}</p>
	</div>
{:else}
	<div class="note {kind}" data-status={mark.status}>
		<Icon name={mark.icon} />
		<!-- The space sits inside <b>: Svelte drops a space at the end of an {#if} block. -->
		<p>{#if head}<b>{`${head} `}</b>{/if}{text}</p>
	</div>
{/if}

<style>
	.note {
		display: grid;
		grid-template-columns: auto minmax(0, 1fr);
		gap: var(--space-1) var(--space-2);
		padding: var(--space-3);
		border-inline-start: 0.375rem solid var(--c-locked-edge);
		border-radius: var(--radius-sm);
		background: var(--c-bg);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	p {
		margin: 0;
	}
	.note :global(.icon) {
		margin-block-start: 0.1em;
	}
	.note :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.mistake {
		border-inline-start-color: var(--c-miss-fill);
	}
	.mistake > :global(.icon) {
		color: var(--c-miss);
	}
	.right {
		border-inline-start-color: var(--c-right-fill);
	}
	.right > :global(.icon) {
		color: var(--c-right);
	}
	/* The personal-data reminder comes first and stands out by a border, an icon and words, not alarm red. */
	.private {
		padding: var(--space-3) var(--space-4);
		border: 0.1875rem solid var(--c-primary);
		border-radius: var(--radius-md);
		background: var(--c-bg-2);
		font-weight: var(--weight-strong);
	}
	.private > :global(.icon) {
		color: var(--c-primary);
	}
	.under18 {
		border: 0;
		border-radius: var(--radius-md);
		background: var(--c-bg-2);
		font-weight: var(--weight-strong);
	}
	.teacher {
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-2);
		padding: var(--space-3) var(--space-4);
		border-inline-start-color: var(--c-primary);
		border-radius: var(--radius-md);
		background: var(--c-bg-2);
	}
	.head {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
	}
	.typed {
		font-size: var(--text-lg);
		white-space: pre-line;
	}
</style>
