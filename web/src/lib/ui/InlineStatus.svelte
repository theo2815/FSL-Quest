<script lang="ts">
	// A state said in a line: an icon and short words, so it reads without colour (NFR-26).
	import Icon from './Icon.svelte';

	type Props = {
		icon: string;
		text: string;
		/** The colour: plain, right, miss (warm, never alarm red), locked or offline. */
		tone?: 'plain' | 'right' | 'miss' | 'locked' | 'offline';
		/** The state's name for the checks (data-status), such as "needs-internet". Defaults to the tone. */
		status?: string;
	};
	let { icon, text, tone = 'plain', status }: Props = $props();
</script>

<p class="status {tone}" data-status={status ?? tone}><Icon name={icon} /><span>{text}</span></p>

<style>
	.status {
		display: flex;
		align-items: flex-start;
		gap: var(--space-2);
		margin: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.status :global(.icon) {
		margin-block-start: 0.1em;
	}
	.status :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.right {
		color: var(--c-right);
	}
	.miss {
		color: var(--c-miss);
	}
	.offline {
		color: var(--c-offline);
	}
</style>
