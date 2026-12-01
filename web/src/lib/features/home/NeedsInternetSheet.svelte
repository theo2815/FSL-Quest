<script lang="ts">
	// SCR-40 Needs internet (F-22; FR-120, FR-125): log in tried offline says so in plain words, and that the lessons
	// still work. Its host screen opens it; "OK, got it" is the safe choice and has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { NeedsInternetEvents } from './NeedsInternetSheet.state.ts';

	let { onOk }: NeedsInternetEvents = $props();
</script>

<Sheet open title={t('s40.title')} onclose={onOk}>
	<Mascot use="offline" line={t('s40.bubble')} />
	<Instruction icon="wifi-off" text={t('s40.ins')} />
	<InlineStatus icon="wifi-off" tone="offline" text={t('s40.more')} />
	{#snippet actions()}
		<Button kind="second" label={t('btn.ok')} autofocus onclick={onOk} />
	{/snippet}
</Sheet>
