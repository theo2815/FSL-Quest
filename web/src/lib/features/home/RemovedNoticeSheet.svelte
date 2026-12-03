<script lang="ts">
	// SCR-66 Removed from a class (F-37; FR-76; owner, Q-27): names the class as typed; the student's own lessons, stars
	// and badges are safe; the class results are hidden from the teacher now and erased within 30 days; ask the teacher
	// if it is a mistake (never saying who removed the student). Home opens it once; "OK, got it" has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { RemovedNoticeEvents, RemovedNoticeState } from './RemovedNoticeSheet.state.ts';

	let { state, onOk, onJoin }: { state: RemovedNoticeState } & RemovedNoticeEvents = $props();
</script>

<Sheet open title={t('s66.title')} onclose={onOk}>
	<p><strong>{state.className}</strong></p>
	<Facts
		items={[
			{ icon: 'star', text: t('s66.safe') },
			{ icon: 'eye-off', text: t('s66.hide') },
			{ icon: 'shield-check', text: t('s63.erase') },
			{ icon: 'message-circle', text: t('s66.ask') }
		]}
	/>
	<Instruction icon="info" text={t('s66.ins')} />
	{#snippet actions()}
		<Button label={t('btn.ok')} autofocus onclick={onOk} />
		<Button kind="second" icon="plus" label={t('s66.join')} onclick={onJoin} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
