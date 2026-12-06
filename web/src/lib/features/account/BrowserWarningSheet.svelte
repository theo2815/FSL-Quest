<script lang="ts">
	// SCR-08 Browser warning, website only (F-06, F-22; FR-127): a guest's progress lives in this browser, and clearing
	// the browser data erases it. Its host screen opens it once; "OK, got it" is the safe choice and has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { BrowserWarningEvents } from './BrowserWarningSheet.state.ts';

	let { onSignUp, onOk }: BrowserWarningEvents = $props();
</script>

<Sheet open title={t('s08.title')} onclose={onOk}>
	<Mascot pose="offline" line={t('s08.bubble')} />
	<!-- With no sign-up event, no line asks the guest to sign up (s2-19-fix, OS-4). -->
	{#if onSignUp}<Instruction icon="log-in" text={t('s08.ins')} />{:else}<Instruction icon="check" text={t('s08.ins.nosignup')} />{/if}
	<p>{t('s08.why')}</p>
	{#snippet actions()}
		{#if onSignUp}<Button icon="log-in" label={t('btn.signup')} onclick={onSignUp} />{/if}
		<Button kind="second" label={t('btn.ok')} autofocus onclick={onOk} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
	}
</style>
