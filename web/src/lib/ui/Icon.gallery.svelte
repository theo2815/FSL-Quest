<script lang="ts">
	// Gallery entry of Icon: every packed icon with its file name. Icon has one state.
	import Icon, { ICONS } from './Icon.svelte';
</script>

<ul>
	{#each ICONS as name (name)}
		<li><Icon {name} /><span>{name}</span></li>
	{/each}
</ul>

<style>
	ul {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(9rem, 1fr));
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	li {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		padding: var(--space-2);
		border-radius: var(--radius-sm);
		background: var(--c-surface);
		overflow-wrap: anywhere;
		font-size: var(--text-sm);
	}
</style>
