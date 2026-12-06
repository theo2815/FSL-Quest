<script lang="ts">
	// SCR-09 at its own address (S2-21, F-010): the Home holder reads the stored results, and this page draws the screen.
	import { t } from '#lib/data/text.svelte.ts';
	import { createHomeHolder } from '#lib/features/home/home.holder.svelte.ts';
	import HomeScreen from '#lib/features/home/HomeScreen.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import { getDeps } from '../wiring.ts';

	const holder = createHomeHolder(getDeps());
	$effect(() => void holder.load());
</script>

{#if holder.state}
	<HomeScreen state={holder.state} {...holder.events} />
{:else}
	<Loading text={t('brand')} />
{/if}
