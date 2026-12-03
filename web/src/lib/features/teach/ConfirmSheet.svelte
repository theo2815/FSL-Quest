<script lang="ts">
	// SCR-79d, SCR-88e, SCR-88f: the confirm behind a row button that changes a student's view or score (OS-2; FR-86,
	// FR-100). One line says what the action does. The safe choice is the main button and has the focus; the action is
	// the second button.
	import { t, type TextKey } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ConfirmEvents, ConfirmState } from './ConfirmSheet.state.ts';

	let { state, onKeep, onConfirm }: { state: ConfirmState } & ConfirmEvents = $props();

	const KINDS: Record<ConfirmState['kind'], { title: TextKey; why: TextKey; ins: TextKey; keep: TextKey; act: TextKey; icon: string; warn: boolean }> = {
		unpublish: { title: 's79d.title', why: 's79b.unpubline', ins: 's79d.ins', keep: 's79d.keep', act: 's79b.unpub', icon: 'eye-off', warn: true },
		excuse: { title: 's88e.title', why: 's88b.excuse.why', ins: 's88e.ins', keep: 's88e.keep', act: 's88b.excuse', icon: 'eye-off', warn: true },
		redo: { title: 's88f.title', why: 's88b.redo.why', ins: 's88f.ins', keep: 's88e.keep', act: 's88b.redo', icon: 'refresh-cw', warn: false }
	};
	const k = $derived(KINDS[state.kind]);
</script>

<Sheet open title={t(k.title)} onclose={onKeep}>
	<p><strong>{state.name}</strong>{#if state.item}<br />{state.item}{/if}</p>
	<InlineStatus icon="info" text={t(k.why)} />
	<Instruction icon={k.icon} text={t(k.ins)} />
	{#snippet actions()}
		<Button label={t(k.keep)} autofocus onclick={onKeep} />
		<Button kind={k.warn ? 'warn' : 'second'} icon={k.icon} label={t(k.act)} onclick={onConfirm} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
