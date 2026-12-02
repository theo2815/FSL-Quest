<script lang="ts">
	// SCR-39 Delete account (F-07; FR-11, NFR-16, NFR-17; RA 10173): what is deleted, that classes are left and taught
	// classes close, when the server erases it, and that this phone becomes a new guest. "Keep my account" is the main
	// button and has the focus; deleting is the warm button.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { DeleteAccountEvents } from './DeleteAccountSheet.state.ts';

	let { onKeep, onDelete }: DeleteAccountEvents = $props();
</script>

<Sheet open title={t('s39d.title')} onclose={onKeep}>
	<Facts
		items={[
			{ icon: 'trash', text: t('s39d.gone') },
			{ icon: 'users', text: t('s39d.class') },
			{ icon: 'shield-check', text: t('s39d.server') },
			{ icon: 'smartphone', text: t('s39d.phone') }
		]}
	/>
	<Instruction icon="triangle-exclamation-point" text={t('s39d.ins')} />
	{#snippet actions()}
		<Button label={t('s39d.keep')} autofocus onclick={onKeep} />
		<Button kind="warn" icon="trash" label={t('s39.delete')} onclick={onDelete} />
	{/snippet}
</Sheet>
