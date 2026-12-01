<script lang="ts" module>
	// The packed Lucide icons (shared/icons/, ISC licence), drawn inline so they take the text colour.
	const files = import.meta.glob<string>('#shared/icons/*.svg', {
		query: '?raw',
		import: 'default',
		eager: true
	});
	const icons = Object.fromEntries(
		Object.entries(files).map(([path, svg]) => [path.replace(/^.*\/|\.svg$/g, ''), svg])
	);

	/** Every icon name, for the gallery. */
	export const ICONS = Object.keys(icons).sort();
</script>

<script lang="ts">
	// Decorative: a state always also has words beside its icon (NFR-26).
	let { name }: { name: string } = $props();
</script>

<!-- eslint-disable-next-line svelte/no-at-html-tags -- our own packed SVG files, never user text -->
<span class="icon" aria-hidden="true">{@html icons[name]}</span>

<style>
	.icon {
		display: inline-flex;
		flex: none;
	}
	.icon :global(svg) {
		inline-size: var(--space-5);
		block-size: var(--space-5);
	}
</style>
