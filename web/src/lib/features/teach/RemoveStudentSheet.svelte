<script lang="ts">
	// SCR-76 Remove a student (F-37; FR-76, FR-125, Q-15, Q-27): the teacher stops seeing their class results at once,
	// the server erases them within 30 days, the student keeps their own progress and sees a notice once. "Keep in
	// class" is the main button and has the focus; "Remove" is the second, warm button, off while offline.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { RemoveStudentEvents, RemoveStudentState } from './RemoveStudentSheet.state.ts';

	let { state, onKeep, onRemove }: { state: RemoveStudentState } & RemoveStudentEvents = $props();
</script>

<Sheet open title={t('s76.title')} onclose={onKeep}>
	<p><strong>{state.name}</strong></p>
	{#if state.offline}
		<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s76b.off')} />
	{:else}
		<Facts
			items={[
				{ icon: 'eye-off', text: t('s76.hide') },
				{ icon: 'shield-check', text: t('s76.erase') },
				{ icon: 'star', text: t('s76.keep') },
				{ icon: 'info', text: t('s76.notice') },
				{ icon: 'key-round', text: t('s76.back') }
			]}
		/>
	{/if}
	<Instruction icon={state.offline ? 'wifi-off' : 'user-minus'} text={t(state.offline ? 's76b.ins' : 's76.ins')} />
	{#snippet actions()}
		<Button label={t('s76.keepbtn')} autofocus onclick={onKeep} />
		<Button kind="warn" icon="user-minus" label={t('btn.remove')} off={state.offline} onclick={onRemove} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
