<script lang="ts">
	// SCR-84 Cancel an exam (F-42; FR-125, FR-130): no student can start it after this, results already handed in are
	// kept, students see Cancelled. "Keep exam" is the main button and has the focus; "Cancel exam" is the second, warm
	// button, off while offline.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CancelExamEvents, CancelExamState } from './CancelExamSheet.state.ts';

	let { state, onKeep, onCancelExam }: { state: CancelExamState } & CancelExamEvents = $props();
</script>

<Sheet open title={t('s84.title')} onclose={onKeep}>
	<p><strong>{state.title}</strong></p>
	{#if state.offline}
		<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s84b.off')} />
	{:else}
		<Facts
			items={[
				{ icon: 'lock', text: t('s84.nostart') },
				{ icon: 'shield-check', text: t('s84.keep') },
				{ icon: 'info', text: t('s84.see') },
				...(state.counts ? [{ icon: 'users', text: t('s84.counts', state.counts) }] : [])
			]}
		/>
	{/if}
	<Instruction icon={state.offline ? 'wifi-off' : 'x'} text={t(state.offline ? 's84b.ins' : 's84.ins')} />
	{#snippet actions()}
		<Button label={t('s84.keepbtn')} autofocus onclick={onKeep} />
		<Button kind="warn" icon="x" label={t('s83c.cancel')} off={state.offline} onclick={onCancelExam} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
