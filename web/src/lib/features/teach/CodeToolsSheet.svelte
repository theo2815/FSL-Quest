<script lang="ts">
	// SCR-74 Join code tools (F-36; FR-73 to FR-75, FR-125): the code large, "Copy code", the switch that lets new
	// students join, and "Reset code". The switch says its state in words (NFR-26) and acts at once: it can be turned back
	// on, and the students already in the class stay. "Done" is the safe choice, set apart from Reset (AF-41).
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import BigCode from '#lib/ui/BigCode.svelte';
	import Switch from '#lib/ui/Switch.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CodeToolsEvents, CodeToolsState } from './CodeToolsSheet.state.ts';

	let { state, onCopy, onSwitch, onReset, onDone }: { state: CodeToolsState } & CodeToolsEvents = $props();

	const ins = $derived(
		state.offline ? (['wifi-off', 's74d.ins'] as const) : state.codeOn ? (['key-round', 's74.ins'] as const) : (['lock-open', 's74c.ins'] as const)
	);
</script>

<Sheet open title={t('s73.tools')} onclose={onDone}>
	<BigCode code={state.code} off={!state.codeOn} state={state.codeOn ? undefined : t('s74c.off')} />
	{#if state.offline}<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s74d.off')} />{/if}
	<Switch
		label={t('s74.join')}
		text={state.codeOn && !state.offline ? t('s74b.stay') : undefined}
		on={state.codeOn}
		onWord={t('mark.on')}
		offWord={t('mark.off')}
		off={state.offline ? t('s39e.need') : undefined}
		onchange={onSwitch}
	/>
	<Instruction icon={ins[0]} text={t(ins[1])} />
	{#snippet actions()}
		{#if state.codeOn}
			<Button icon="copy" label={t('btn.copy')} onclick={onCopy} />
			<Button kind="second" icon="refresh-cw" label={t('s74.reset')} off={state.offline} onclick={onReset} />
		{/if}
		<span class="done"><Button kind="quiet" label={t('btn.done')} autofocus onclick={onDone} /></span>
	{/snippet}
</Sheet>

<style>
	/* More room above "Done" than between Copy and Reset, so a tap meant for Done never lands on Reset. */
	.done {
		display: grid;
		margin-block-start: var(--space-3);
	}
</style>
