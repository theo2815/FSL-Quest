<script lang="ts">
	// SCR-56h Hand in an exam (FR-98, OS-21): opened by "Hand in now" on any exam item. It counts the items with no answer
	// yet and says what closing the app does instead, as NFR-41 has it. "Keep going" is the main button and has the focus,
	// so a slip never ends an exam.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { handInLine } from './main.ts';
	import type { HandInEvents, HandInState } from './HandInSheet.state.ts';

	let { state, onStay, onHandIn }: { state: HandInState } & HandInEvents = $props();
</script>

<Sheet open title={t('s56h.title')} onclose={onStay}>
	<p><strong>{handInLine(state.unanswered, state.total)}</strong></p>
	<Note text={t('s56h.close')} />
	<Instruction icon="check" text={t('s56h.ins')} />
	{#snippet actions()}
		<Button label={t('s56h.stay')} autofocus onclick={onStay} />
		<Button kind="second" icon="check" label={t('s56g.handin')} onclick={onHandIn} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
	}
</style>
