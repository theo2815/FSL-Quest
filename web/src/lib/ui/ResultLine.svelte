<script lang="ts">
	// A result as a count ("7 of 10 right"), never a percent (FR-52, FR-102).
	let { text, small = false }: { text: string; small?: boolean } = $props();
</script>

<p class="result" class:small>{text}</p>

<style>
	.result {
		margin: 0;
		font: 400 var(--text-3xl) / var(--leading-tight) var(--font-display);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.small {
		font-size: var(--text-xl);
	}
</style>
