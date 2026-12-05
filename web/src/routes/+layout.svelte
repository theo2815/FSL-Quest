<script lang="ts">
	import '#shared/tokens/tokens.css';
	import { onMount } from 'svelte';
	import { loadPaused } from '#lib/data/motion.svelte.ts';
	import { applyUrlLang, startDevice } from '#lib/data/settings.svelte.ts';
	import { store } from '#lib/data/store.ts';
	import { lang } from '#lib/data/text.svelte.ts';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();

	// The page draws only once the stored settings are read, so a stored language never shows one English frame first
	// (F-018). The gallery draws at once, keeps its ?lang= language and reads only the map's stored Pause choice (IM-5).
	const gallery = import.meta.env.MODE === 'gallery';
	let ready = $state(gallery);

	onMount(async () => {
		if (!gallery) await startDevice();
		applyUrlLang(location.search); // over the stored language, and not saved
		ready = true;
		if (gallery) loadPaused((await store.settings.get())?.paused);
	});

	// <html lang> follows the text language, so a screen reader picks the right voice.
	$effect(() => {
		document.documentElement.lang = lang();
	});
</script>

{#if ready}
	{@render children()}
{/if}

<style>
	:global(body) {
		margin: 0;
		background: var(--c-bg);
		color: var(--c-text);
		font-family: var(--font-body);
		font-size-adjust: from-font;
		line-height: var(--leading-body);
	}
</style>
