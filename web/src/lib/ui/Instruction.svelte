<script lang="ts">
	// What to do on this screen: an icon and a line of 12 words or fewer (tools/words.py checks the line).
	// It carries the instruction, so the screen works with the character hidden (NFR-23).
	import Icon from './Icon.svelte';

	let { icon, text }: { icon: string; text: string } = $props();
</script>

<p class="ins" data-instruction><Icon name={icon} /><span>{text}</span></p>

<style>
	.ins {
		display: flex;
		align-items: flex-start;
		gap: var(--space-2);
		margin: 0;
		font-size: var(--text-lg);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.ins :global(.icon) {
		margin-block-start: 0.1em;
		color: var(--c-primary);
	}
	.ins :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
</style>
