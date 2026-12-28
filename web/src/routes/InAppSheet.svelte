<script lang="ts">
	// Told once, at the first page opened in a browser inside another app: progress made there stays there, so the time to
	// leave is before the first lesson. On a first open it waits for the language choice, to speak that language.
	import { page } from '$app/state';
	import { markShown } from '#lib/data/settings.svelte.ts';
	import { t } from '#lib/data/text.svelte.ts';
	import Button from '#lib/ui/Button.svelte';
	import InAppGuide from '#lib/ui/InAppGuide.svelte';
	import Sheet from '#lib/ui/Sheet.svelte';
	import { IN_APP_SHEET, inAppSheetDue } from './inappsheet.ts';

	const path = $derived(page.url.pathname);
	const close = () => markShown(IN_APP_SHEET);
</script>

{#if inAppSheetDue() && path !== '/' && path !== '/language'}
	<Sheet open title={t('inapp.title')} onclose={close}>
		<!-- From Welcome the other browser starts at the start page, so it asks for the language too. -->
		<InAppGuide {t} url={path === '/welcome' ? page.url.origin : page.url.href} />
		{#snippet actions()}<Button kind="second" label={t('btn.notnow')} autofocus onclick={close} />{/snippet}
	</Sheet>
{/if}
