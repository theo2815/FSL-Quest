<script lang="ts">
	// Test mode (S3-20b, FR-129, F-433): a study build only. Elsewhere the study wall (S3-07c) stubs the test-mode
	// imports, so they read undefined: the page builds the holder and draws the screen only in a study build.
	import { cameraSigns } from '#lib/core/content.ts';
	import { accuracy } from '#lib/data/accuracy.ts';
	import { buildKind } from '#lib/data/buildKind.ts';
	import { findSign, meaning } from '#lib/data/content.ts';
	import { lang } from '#lib/data/text.svelte.ts';
	import AccuracyTestScreen from '#lib/features/accuracytest/AccuracyTestScreen.svelte';
	import { createAccuracyHolder, downloadText } from '#lib/features/accuracytest/accuracytest.holder.svelte.ts';
	import { getDeps } from '../wiring.ts';

	const d = getDeps();
	const holder =
		buildKind() === 'study'
			? createAccuracyHolder({
					checker: d.checker,
					numbers: d.numbers,
					store: accuracy,
					signs: [...cameraSigns(d.content, buildKind())].map((id) => ({ id, label: meaning(findSign(d.content, id)!, lang()) })),
					clock: d.clock,
					save: downloadText,
					back: () => d.nav.home()
				})
			: null;

	$effect(() => {
		if (!holder) return;
		void holder.start();
		const stop = () => holder.stop();
		addEventListener('pagehide', stop);
		return () => {
			removeEventListener('pagehide', stop);
			stop();
		};
	});
</script>

{#if holder}<AccuracyTestScreen state={holder.view} {...holder.events} />{/if}
