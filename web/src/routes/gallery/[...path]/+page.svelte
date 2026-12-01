<script lang="ts">
	import { page } from '$app/state';

	// The gallery exists only in the gallery build (`vite --mode gallery`); the release build drops this import.
	const gallery = import.meta.env.MODE === 'gallery' ? import('../Gallery.svelte') : null;
</script>

{#if gallery}
	{#await gallery then { default: Gallery }}
		<Gallery path={page.params.path ?? ''} />
	{/await}
{/if}
