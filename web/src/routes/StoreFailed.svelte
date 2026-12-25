<script lang="ts">
	// The device's rows could not be read (NFR-33): Android's StoreFailedScreen. A new try, and Home unless this is Home.
	import { t } from '#lib/data/text.svelte.ts';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import Button from '#lib/ui/Button.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import { getDeps } from './wiring.ts';

	let { onTryAgain, atHome = false }: { onTryAgain: () => void; atHome?: boolean } = $props();
</script>

<AppFrame>
	<CardScreen>
		<div role="status"><InlineStatus icon="triangle-exclamation-point" tone="miss" status="store-failed" text={t('err.generic')} /></div>
		<ActionRow>
			<Button icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
			{#if !atHome}<Button kind="second" label={t('btn.tohome')} onclick={() => getDeps().nav.home()} />{/if}
		</ActionRow>
	</CardScreen>
</AppFrame>
