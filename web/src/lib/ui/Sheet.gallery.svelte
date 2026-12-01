<script lang="ts">
	// Gallery entry of Sheet: the sign-up reminder (SCR-08) opens on load, with a long title; the leave-class confirm
	// (SCR-63, a step that cannot be undone) opens from its button. A bottom sheet at 360 px, a dialog at 1366 px.
	// Esc, the back gesture or a tap outside closes it; the safe choice has the focus.
	import Sheet from './Sheet.svelte';
	import Button from './Button.svelte';
	import Instruction from './Instruction.svelte';
	import Mascot from './Mascot.svelte';

	let { t }: { t: (key: string) => string } = $props();
	let shown = $state<'remind' | 'leave' | null>('remind');
	const close = () => (shown = null);
</script>

<div class="states">
	<div class="cell">
		<Button kind="second" label={t('s08.title')} onclick={() => (shown = 'remind')} />
		<small>opens the reminder (open on load)</small>
	</div>
	<div class="cell">
		<Button kind="second" label={t('s63.title')} onclick={() => (shown = 'leave')} />
		<small>opens the confirm of a step that cannot be undone</small>
	</div>
</div>

<Sheet open={shown === 'remind'} title={t('s08.title')} onclose={close}>
	<Mascot line={t('s08.bubble')} />
	<Instruction icon="cloud-check" text={t('s08.ins')} />
	<p>{t('s08.why')}</p>
	{#snippet actions()}
		<Button icon="log-in" label={t('btn.signup')} onclick={close} />
		<Button kind="second" label={t('btn.notnow')} autofocus onclick={close} />
	{/snippet}
</Sheet>

<Sheet open={shown === 'leave'} title={t('s63.title')} onclose={close}>
	<Instruction icon="log-out" text={t('s63.ins')} />
	<p>{t('s63.hide')}</p>
	{#snippet actions()}
		<Button kind="warn" icon="log-out" label={t('s53.leave')} onclick={close} />
		<Button kind="second" label={t('s63.stay')} autofocus onclick={close} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
	}
</style>
