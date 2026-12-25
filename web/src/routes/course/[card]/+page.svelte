<script lang="ts">
	// SCR-10 at its own address (S2-21, F-010): one course's quest map. A card the content lacks, or one still locked,
	// goes to Home. A stop not yet on this device, tapped offline, opens SCR-40 here instead (S2-29b).
	import { page } from '$app/state';
	import type { CardId } from '#lib/core/ids.ts';
	import { t } from '#lib/data/text.svelte.ts';
	import { createQuestMapHolder } from '#lib/features/home/questmap.holder.svelte.ts';
	import QuestMapScreen from '#lib/features/home/QuestMapScreen.svelte';
	import NeedsInternetSheet from '#lib/features/home/NeedsInternetSheet.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import StoreFailed from '../../StoreFailed.svelte';
	import { getDeps } from '../../wiring.ts';

	// The holder checks the card against the content, so any word typed in the address is safe here.
	const holder = $derived(createQuestMapHolder(getDeps(), (page.params.card ?? '') as CardId));
	$effect(() => void holder.load());
	$effect(() => holder.start());
</script>

{#if holder.state}
	<QuestMapScreen state={holder.state} {...holder.events} />
	{#if holder.offline.sheet}<NeedsInternetSheet state={holder.offline.sheet} {...holder.offline.events} />{/if}
{:else if holder.failed}
	<StoreFailed onTryAgain={() => void holder.load()} />
{:else}
	<Loading text={t('brand')} />
{/if}
