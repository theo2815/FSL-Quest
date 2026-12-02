<script lang="ts">
	// SCR-74 Reset the code: confirm (F-36; FR-74). The old code stops working at once and the students stay. "Keep this
	// code" is the main button and has the focus; the step that cannot be undone is the second, warm button.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ResetCodeEvents } from './ResetCodeSheet.state.ts';

	let { onKeep, onReset }: ResetCodeEvents = $props();
</script>

<Sheet open title={t('s74b.title')} onclose={onKeep}>
	<Facts
		items={[
			{ icon: 'lock', text: t('s74b.old') },
			{ icon: 'users', text: t('s74b.stay') },
			{ icon: 'key-round', text: t('s74b.new') }
		]}
	/>
	<Instruction icon="refresh-cw" text={t('s74b.ins')} />
	{#snippet actions()}
		<Button label={t('s74b.keep')} autofocus onclick={onKeep} />
		<Button kind="warn" icon="refresh-cw" label={t('s74.reset')} onclick={onReset} />
	{/snippet}
</Sheet>
