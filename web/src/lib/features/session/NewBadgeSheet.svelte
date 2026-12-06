<script lang="ts">
	// SCR-25 New badge (F-17; FR-58): the badge just earned, with its rule and its state in an icon and words. A bottom
	// sheet on a phone, a centred dialog from a tablet. Its host screen, the lesson summary, opens it.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Badge from '#lib/ui/Badge.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { NewBadgeEvents, NewBadgeState } from './NewBadgeSheet.state.ts';

	let { state, onOk }: { state: NewBadgeState } & NewBadgeEvents = $props();
</script>

<Sheet open title={t('s25.title')} onclose={onOk}>
	<Mascot use="new-badge" small line={t('bao.s25')} />
	{#each state.badges as b (b.name)}
		<Badge earned name={b.name} rule={b.rule} state={t('badge.earned')} />
	{/each}
	<Instruction icon="trophy" text={t('s25.ins')} />
	{#snippet actions()}
		<Button kind="go" label={t('btn.ok')} autofocus onclick={onOk} />
	{/snippet}
</Sheet>
