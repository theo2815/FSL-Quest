<script lang="ts">
	// The Sign Check test page (sign-check-test-page): a dev or study build only. In a normal build its wall
	// (vite-plugins/test-page.ts) empties these imports and +page.ts answers "not found" before this page is drawn.
	// Namespace imports: an emptied file has no named exports.
	import { cameraSigns } from '#lib/core/content.ts';
	import { buildKind } from '#lib/data/buildKind.ts';
	import { findSign, meaning } from '#lib/data/content.ts';
	import { lang } from '#lib/data/text.svelte.ts';
	import * as checkerFile from '#lib/features/signchecktest/checkerFile.ts';
	import SignCheckTestScreen from '#lib/features/signchecktest/SignCheckTestScreen.svelte';
	import * as testPage from '#lib/features/signchecktest/signchecktest.holder.svelte.ts';
	import { getDeps } from '../wiring.ts';

	const d = getDeps();
	const signs = [...cameraSigns(d.content, buildKind())];
	// The gallery build has no camera letters, so there is nothing to test.
	const holder =
		buildKind() === 'normal' || signs.length === 0
			? null
			: testPage.createSignCheckTestHolder({
					checker: d.checker,
					numbers: d.numbers,
					signs,
					letters: [...d.content.signs.values()].filter((s) => s.kind !== 'word').map((s) => s.id),
					sign: (id) => {
						const s = findSign(d.content, id)!;
						return { name: meaning(s, lang()), photoSrc: s.media?.photo };
					},
					file: checkerFile.CHECKER_FILE,
					browser: navigator.userAgent,
					// Reached at each call: a browser that blocks site data throws on the word itself, and counts.ts catches it there.
					storage: { getItem: (k) => localStorage.getItem(k), setItem: (k, v) => localStorage.setItem(k, v) },
					now: () => performance.now(),
					copy: async (text) => navigator.clipboard.writeText(text), // async: a browser with no clipboard also says "did not work"
					back: () => d.nav.home()
				});

	// The camera goes off on leaving the page and on a hidden tab (FR-54); the next tap on a letter opens it again.
	$effect(() => {
		if (!holder) return;
		const hidden = () => document.visibilityState === 'hidden' && holder.stop('the page was hidden');
		const gone = () => holder.stop('the page was left');
		document.addEventListener('visibilitychange', hidden);
		addEventListener('pagehide', gone);
		return () => {
			document.removeEventListener('visibilitychange', hidden);
			removeEventListener('pagehide', gone);
			gone();
		};
	});
</script>

{#if holder}<SignCheckTestScreen state={holder.view} {...holder.events} />{/if}
