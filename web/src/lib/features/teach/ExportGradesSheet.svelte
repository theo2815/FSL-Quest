<script lang="ts">
	// SCR-92 Export grades (F-48; FR-76, FR-104, FR-114, FR-115, FR-125; RA 10173): the personal-data reminder comes first,
	// above what the file holds and above "Download". "Download" only reports an event: no file is made here.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ExportGradesEvents, ExportGradesState } from './ExportGradesSheet.state.ts';

	let { state, onDownload, onCancel }: { state: ExportGradesState } & ExportGradesEvents = $props();
</script>

<Sheet open title={t('s92.title')} onclose={onCancel}>
	{#if state.status === 'no-students'}
		<InlineStatus icon="users" status="empty" text={t('s92b.none')} />
		<Instruction icon="share-2" text={t('s92b.ins')} />
	{:else}
		<Note kind="private" text={t('s92.remind')} />
		{#if state.status === 'offline'}
			<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s92c.off')} />
			<Instruction icon="wifi-off" text={t('s92c.ins')} />
		{:else}
			<p><strong>{t('s92.in')}</strong></p>
			<Facts
				items={[
					{ icon: 'users', text: t('s92.rows') },
					{ icon: 'list-checks', text: t('s92.cols') },
					// Which personal data, and how a mark shows (OS-25: names only, no emails; FR-114, FR-115).
					{ icon: 'user', text: t('s92.data') },
					{ icon: 'star', text: t('s92.bestcol') },
					{ icon: 'user-minus', text: t('s92.removed') },
					{ icon: 'download', text: t('s92.xlsx') },
					...(state.file ? [{ icon: 'clipboard-list', text: t('s92.file', { file: state.file }) }] : [])
				]}
			/>
			<Instruction icon="download" text={t('s92.ins')} />
		{/if}
	{/if}
	{#snippet actions()}
		<Button icon="download" label={t('s92.dl')} off={state.status !== 'ready'} onclick={onDownload} />
		<Button kind="second" label={t('btn.cancel')} autofocus onclick={onCancel} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
	}
</style>
