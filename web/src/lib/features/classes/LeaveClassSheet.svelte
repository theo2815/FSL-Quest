<script lang="ts">
	// SCR-63 Leave a class (F-25; FR-80): the teacher stops seeing the class results at once, the server erases them
	// within 30 days, class lessons not finished go away, the student's own progress stays. "Stay in class" is the main
	// button and has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { LeaveClassEvents, LeaveClassState } from './LeaveClassSheet.state.ts';

	let { state, onStay, onLeave }: { state: LeaveClassState } & LeaveClassEvents = $props();
</script>

<Sheet open title={t('s63.title')} onclose={onStay}>
	<p><strong>{state.className}</strong></p>
	<Facts
		items={[
			{ icon: 'eye-off', text: t('s63.hide') },
			{ icon: 'shield-check', text: t('s63.erase') },
			{ icon: 'book-open', text: t('s63.lessons') },
			{ icon: 'star', text: t('s63.keep') },
			{ icon: 'key-round', text: t('s63.back') }
		]}
	/>
	<Instruction icon="log-out" text={t('s63.ins')} />
	{#snippet actions()}
		<Button label={t('s63.stay')} autofocus onclick={onStay} />
		<Button kind="warn" icon="log-out" label={t('s53.leave')} onclick={onLeave} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
