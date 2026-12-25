<script lang="ts">
	// The replay of one lesson as a practice set (S2-25, F-010, FR-66). The holder sends a locked or unknown lesson back
	// to Practice and writes nothing.
	import { page } from '$app/state';
	import { createPracticeRunHolder } from '#lib/features/session/practicerun.holder.svelte.ts';
	import PracticeRun from '../../PracticeRun.svelte';
	import { getDeps } from '../../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createPracticeRunHolder(d, 'lesson', page.params.id ?? ''));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
</script>

<PracticeRun view={holder.view} onList={() => d.nav.practice()} onTryAgain={() => void holder.start()} />
