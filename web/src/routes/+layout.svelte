<script lang="ts">
	import '#shared/tokens/tokens.css';
	import { lang, setLang, LANGS, type Lang } from '#lib/data/text.svelte.ts';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();

	// shortcut: ?lang=fil or ?lang=ceb picks the text language until Settings stores it (S2).
	$effect(() => {
		const asked = new URLSearchParams(location.search).get('lang');
		if (LANGS.includes(asked as Lang)) setLang(asked as Lang);
	});

	// <html lang> follows the text language, so a screen reader picks the right voice.
	$effect(() => {
		document.documentElement.lang = lang();
	});
</script>

{@render children()}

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
