<script lang="ts">
	// SCR-09 at its own address (S2-21, F-010): the Home holder reads the stored results, and this page draws the screen.
	// One sheet at a time (S2-29b): the browser warning (SCR-08, FR-127) first, then the install sheet (SCR-42, FR-121).
	// Both wait for the layout's in-app browser sheet.
	import { t } from '#lib/data/text.svelte.ts';
	import BrowserWarningSheet from '#lib/features/account/BrowserWarningSheet.svelte';
	import { createBrowserWarningHolder } from '#lib/features/account/browserwarning.holder.svelte.ts';
	import { createInstallHolder } from '#lib/features/home/install.holder.svelte.ts';
	import InstallSheet from '#lib/features/home/InstallSheet.svelte';
	import { createHomeHolder } from '#lib/features/home/home.holder.svelte.ts';
	import HomeScreen from '#lib/features/home/HomeScreen.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import StoreFailed from '../StoreFailed.svelte';
	import { inAppSheetDue } from '../inappsheet.ts';
	import { getDeps } from '../wiring.ts';

	const deps = getDeps();
	const holder = createHomeHolder(deps);
	const warning = createBrowserWarningHolder(deps);
	const install = createInstallHolder({ blocked: () => warning.open });
	$effect(() => void holder.load());
	$effect(() => void warning.load());
	$effect(() => install.start());
</script>

{#if holder.state}
	<HomeScreen state={holder.state} {...holder.events} />
	{#if inAppSheetDue()}
		<!-- The layout shows it. -->
	{:else if warning.open}
		<BrowserWarningSheet {...warning.events} />
	{:else if install.open && install.state}
		<InstallSheet state={install.state} {...install.events} />
	{/if}
{:else if holder.failed}
	<StoreFailed atHome onTryAgain={() => void holder.load()} />
{:else}
	<Loading text={t('brand')} />
{/if}
