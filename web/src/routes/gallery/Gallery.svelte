<script lang="ts">
	/* eslint-disable svelte/no-navigation-without-resolve -- the gallery's links keep ?lang and ?character, which the rule cannot see past; href() puts every path through resolve(). */
	// The gallery (UB-05): every ui piece and every screen sample, in the 3 languages, with the character on or off.
	// It is a tool, not the app: only in the gallery build, and its own links are plain <a> (eslint.config.js).
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { SvelteURLSearchParams } from 'svelte/reactivity';
	import { lang, setLang, t, LANGS, type Lang } from '#lib/data/text.svelte.ts';
	import { entries } from './entries.ts';

	let { path }: { path: string } = $props();

	const entry = $derived(entries.find((e) => e.path === path));
	const characterOff = $derived(page.url.searchParams.get('character') === 'off');
	const screens = $derived(Object.groupBy(entries.filter((e) => e.kind === 'screen'), (e) => e.screen!));

	// ?lang= picks the language on every gallery page, also after moving inside the gallery.
	$effect(() => {
		const asked = page.url.searchParams.get('lang') as Lang;
		if (LANGS.includes(asked)) setLang(asked);
	});

	/** A gallery address that keeps the language and the character switch. */
	function href(to: string, change: Record<string, string> = {}) {
		const query = new SvelteURLSearchParams(page.url.search);
		for (const [key, value] of Object.entries(change)) query.set(key, value);
		const search = query.toString();
		return resolve('/gallery/[...path]', { path: to }) + (search && '?' + search);
	}

	// The tap-through: each event of a sample opens the mockup state its `leads` names.
	const events = $derived(
		Object.fromEntries(
			Object.entries(entry?.sample?.leads ?? {}).map(([event, to]) => [
				event,
				() => to && goto(href(`screen/${to}`))
			])
		)
	);
</script>

<svelte:head>
	<title>{entry ? `${entry.title} · ` : ''}Gallery · FSL QUEST</title>
</svelte:head>

<div class="gallery" data-gallery="FSLQ-GALLERY" data-character={characterOff ? 'off' : 'on'}>
	<nav aria-label="Gallery">
		<a href={href('')}>All entries</a>
		{#each LANGS as l (l)}
			<a href={href(path, { lang: l })} aria-current={l === lang() ? 'true' : undefined}>{l.toUpperCase()}</a>
		{/each}
		<a href={href(path, { character: characterOff ? 'on' : 'off' })}>Character {characterOff ? 'off' : 'on'}</a>
	</nav>

	{#if !path}
		<main class="index">
			<h1>FSL QUEST gallery</h1>
			<h2>Pieces</h2>
			<ul>
				{#each entries.filter((e) => e.kind === 'ui') as e (e.path)}
					<li><a href={href(e.path)} data-entry-link={e.path}>{e.title}</a></li>
				{/each}
			</ul>
			<h2>Screens</h2>
			{#each Object.entries(screens) as [screen, samples] (screen)}
				<h3>{screen}</h3>
				<ul>
					{#each samples ?? [] as e (e.path)}
						<li><a href={href(e.path)} data-entry-link={e.path}>{e.sample?.mockup}</a></li>
					{/each}
				</ul>
			{:else}
				<p>No screen has a sample yet.</p>
			{/each}
		</main>
	{:else if entry}
		<!-- Keyed: while the next entry loads, the last screen must not get the next screen's state (a tap-through, AF-33). -->
		{#key entry}{#await entry.load() then Shown}
			{#if entry.kind === 'screen'}
				<div data-entry={entry.path} data-screen={entry.screen}>
					<Shown state={entry.sample?.state} {...entry.sample?.props} {...events} />
				</div>
			{:else}
				<main class="piece" data-entry={entry.path}>
					<h1>{entry.title}</h1>
					<!-- ui cannot import the text loader (code-structure.md § 3), so the gallery hands it the words, as on Android. -->
					<Shown {t} />
				</main>
			{/if}
		{:catch error}
			<main class="piece"><h1>{entry.title}</h1><p>{String(error)}</p></main>
		{/await}{/key}
	{:else}
		<main class="piece"><h1>Not in the gallery: {path}</h1></main>
	{/if}
</div>

<style>
	nav {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-1) var(--space-3);
		padding: var(--space-2) var(--space-4);
		background: var(--c-bg-2);
	}
	a {
		display: inline-flex;
		align-items: center;
		min-block-size: var(--tap-min);
		color: var(--c-link);
	}
	a:focus-visible {
		outline: var(--focus-ring);
		outline-offset: var(--focus-gap);
	}
	nav a[aria-current] {
		font-weight: var(--weight-strong);
	}
	main {
		padding: var(--space-4);
		max-inline-size: 80rem;
		margin-inline: auto;
	}
	h1,
	h2,
	h3 {
		font-family: var(--font-display);
		font-weight: var(--weight-body);
		line-height: var(--leading-tight);
		/* A piece's name is one long word ("InlineStatus"): at 320 px and 200% text it must break, not push the page. */
		overflow-wrap: anywhere;
	}
	.index ul {
		display: flex;
		flex-wrap: wrap;
		gap: 0 var(--space-4);
		padding: 0;
		list-style: none;
	}
	/* A piece's entry shows its states as cells, each named in a small caption (UB-12). */
	.piece :global(.states) {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 14rem), 1fr));
		gap: var(--space-5) var(--space-4);
		align-items: start;
		margin-block-end: var(--space-6);
	}
	.piece :global(.cell) {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		justify-items: start;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	.piece :global(.cell > small) {
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	/* A frame (AppFrame, a layout) takes its layout from its own width, so each one gets the full width, in a box (UB-13). */
	.piece :global(.frames) {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-6);
		margin-block-end: var(--space-6);
	}
	.piece :global(.shot) {
		inline-size: 100%;
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		overflow: clip;
	}
	/* The character switch: every Mascot at once (NFR-23). */
	.gallery[data-character='off'] :global([data-mascot]) {
		display: none !important;
	}
</style>
