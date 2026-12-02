<script lang="ts">
	// SCR-39 Log out (F-07; FR-09): when everything is backed up, a plain confirm. When results are still waiting, the
	// warning comes first and the main button keeps them: wait for internet. The safe choice has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { LogOutEvents, LogOutState } from './LogOutSheet.state.ts';

	let { state, onLogOut, onStay }: { state: LogOutState } & LogOutEvents = $props();
</script>

{#if state.waiting}
	<Sheet open title={t('s39c.title', { n: state.waiting })} onclose={onStay}>
		<InlineStatus icon="refresh-cw" status="waiting" text={t('s39c.why')} />
		<p>{t('s39c.lose')}</p>
		<Instruction icon="wifi-off" text={t('s39c.ins')} />
		{#snippet actions()}
			<Button icon="refresh-cw" label={t('s39c.wait')} autofocus onclick={onStay} />
			<Button kind="warn" icon="log-out" label={t('s39c.anyway')} onclick={onLogOut} />
		{/snippet}
	</Sheet>
{:else}
	<Sheet open title={t('s39b.title')} onclose={onStay}>
		<InlineStatus icon="cloud-check" tone="right" status="backed-up" text={t('s39b.safe')} />
		<p>{t('s39b.more')}</p>
		<Instruction icon="log-out" text={t('s39b.ins')} />
		{#snippet actions()}
			<Button icon="log-out" label={t('s39.logout')} onclick={onLogOut} />
			<Button kind="quiet" label={t('btn.cancel')} autofocus onclick={onStay} />
		{/snippet}
	</Sheet>
{/if}

<style>
	p {
		margin: 0;
	}
</style>
