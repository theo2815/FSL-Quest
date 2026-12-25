<script lang="ts">
	// A practice set at its own address (S2-25, F-010): Review my mistakes or a shuffle. The holder sends any other kind
	// back to Practice. A set is never saved, so a reload starts a new one.
	import { page } from '$app/state';
	import type { PracticeKind } from '#lib/core/practice.ts';
	import { createPracticeRunHolder } from '#lib/features/session/practicerun.holder.svelte.ts';
	import PracticeRun from '../PracticeRun.svelte';
	import { getDeps } from '../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createPracticeRunHolder(d, (page.params.kind ?? '') as PracticeKind));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
</script>

<PracticeRun view={holder.view} onList={() => d.nav.practice()} onTryAgain={() => void holder.start()} />
