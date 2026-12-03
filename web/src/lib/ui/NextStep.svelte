<script lang="ts">
	// The next step on Home and the quest map: a label, the lesson's name and the game button (FR-24).
	import Button from './Button.svelte';

	type Props = {
		/** Such as "Your next step". */
		label: string;
		/** The lesson's name, such as "FSL Alphabet · Lesson 1". */
		name: string;
		/** The game button's words, such as "Start" or "Continue". */
		action: string;
		icon?: string;
		/** The card is the screen's instruction (no "Tap ..." line beside it), so it stays in view with the character
		    hidden (NFR-23, AF-26). */
		instruction?: boolean;
		onstart?: () => void;
	};
	let { label, name, action, icon = 'play', instruction = false, onstart }: Props = $props();
	const id = $props.id();
</script>

<section class="next" aria-labelledby={id} data-instruction={instruction || undefined}>
	<p class="label">{label}</p>
	<h3 class="name" {id}>{name}</h3>
	<Button kind="go" {icon} label={action} onclick={onstart} />
</section>

<style>
	.next {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		/* Full width wherever it sits, its button too, also in a parent that packs items to the start (AF-7). */
		justify-self: stretch;
		gap: var(--space-3);
		padding: var(--space-4);
		border: 0.1875rem solid var(--c-primary);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.label {
		margin: 0;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	.name {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
