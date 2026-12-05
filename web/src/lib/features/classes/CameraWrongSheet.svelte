<script lang="ts">
	// SCR-60 "Report a camera miss" (F-30; FR-110): says that only the name, the sign and the item are sent, never a
	// video or a picture; the camera never kept one. Offline the flag is saved and waits, and the saved sheet names the
	// item. Its host screen opens it; the safe choice has the focus. No character.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CameraWrongEvents, CameraWrongState } from './CameraWrongSheet.state.ts';

	let { state, onSend, onClose }: { state: CameraWrongState } & CameraWrongEvents = $props();
</script>

{#if state.saved}
	<Sheet open title={t('s60b.title')} onclose={onClose}>
		<p><strong>{t('s60.item', { work: state.work, n: state.item })}</strong></p>
		<InlineStatus icon="refresh-cw" tone="offline" status="waiting" text={t('s60b.wait')} />
		<p>{t('s60b.msg')}</p>
		<Instruction icon="check" text={t('s60b.ins')} />
		{#snippet actions()}
			<Button label={t('btn.ok')} autofocus onclick={onClose} />
		{/snippet}
	</Sheet>
{:else}
	<Sheet open title={t('s57.flag')} onclose={onClose}>
		<p>{t('s60.msg')}</p>
		<p><strong>{t('s60.only')}</strong></p>
		<Facts
			items={[
				{ icon: 'user', text: t('s60.name') },
				{ icon: 'type', text: t('s60.sign', { sign: state.sign.word }) },
				{ icon: 'list-checks', text: t('s60.item', { work: state.work, n: state.item }) }
			]}
		/>
		<InlineStatus icon="camera-off" status="no-video" text={t('s60.novideo')} />
		<Instruction icon="flag" text={t('s60.ins')} />
		{#snippet actions()}
			<Button icon="flag" label={t('s60.send')} onclick={onSend} />
			<Button kind="quiet" label={t('btn.cancel')} autofocus onclick={onClose} />
		{/snippet}
	</Sheet>
{/if}

<style>
	p {
		margin: 0;
	}
</style>
