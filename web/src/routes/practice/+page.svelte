<script lang="ts">
	// SCR-36 at its own address (S2-25, F-010): the Practice holder reads the stored results and notes, and this page
	// draws the screen.
	import { t } from '#lib/data/text.svelte.ts';
	import { createPracticeHolder } from '#lib/features/practice/practice.holder.svelte.ts';
	import PracticeScreen from '#lib/features/practice/PracticeScreen.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import StoreFailed from '../StoreFailed.svelte';
	import { getDeps } from '../wiring.ts';

	const holder = createPracticeHolder(getDeps());
	$effect(() => void holder.load());
</script>

{#if holder.state}
	<PracticeScreen state={holder.state} {...holder.events} />
{:else if holder.failed}
	<StoreFailed onTryAgain={() => void holder.load()} />
{:else}
	<Loading text={t('brand')} />
{/if}
