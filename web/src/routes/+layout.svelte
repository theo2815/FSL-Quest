<script lang="ts">
	import '#shared/tokens/tokens.css';
	import { onMount } from 'svelte';
	import { buildKind, indexable, previewLine } from '#lib/data/buildKind.ts';
	import { loadPaused } from '#lib/data/motion.svelte.ts';
	import { startDevice } from '#lib/data/settings.svelte.ts';
	import { store } from '#lib/data/store.ts';
	import { lang, t } from '#lib/data/text.svelte.ts';
	import Note from '#lib/ui/Note.svelte';
	// Keeps the browser's install offer from app start: it may come before Home, where SCR-42 offers it (S2-29b, FR-121).
	import '#lib/features/home/install.holder.svelte.ts';
	import type { LayoutProps } from './$types';
	import InAppSheet from './InAppSheet.svelte';
	import StoreFailed from './StoreFailed.svelte';

	let { children }: LayoutProps = $props();

	// The page draws only once the stored settings are read, so a stored language never shows one English frame first
	// (F-018). The gallery draws at once, keeps its ?lang= language and reads only the map's stored Pause choice (IM-5).
	const gallery = import.meta.env.MODE === 'gallery';
	let ready = $state(gallery);
	let failed = $state(false);
	// S2-16: a dev or study build says what it is, and asks search engines not to list it (F-036, F-057).
	const kind = buildKind();

	// Settings that cannot be read say nothing of the learner, so no page opens: not the first open, not in another language.
	async function start() {
		try {
			await startDevice();
			ready = true;
		} catch {
			failed = true;
		}
	}

	onMount(async () => {
		if (gallery) loadPaused((await store.settings.get().catch(() => undefined))?.paused);
		else await start();
	});

	// <html lang> follows the text language, so a screen reader picks the right voice.
	$effect(() => {
		document.documentElement.lang = lang();
	});
</script>

<svelte:head>
	{#if !indexable(kind)}
		<meta name="robots" content="noindex" />
	{/if}
</svelte:head>

{#if ready || failed}
	{#if previewLine(kind) && !gallery}
		<Note text={t('build.preview')} />
	{/if}
	{#if ready}
		{@render children()}
		{#if !gallery}<InAppSheet />{/if}
	{:else}
		<StoreFailed atHome onTryAgain={() => void start()} />
	{/if}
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
