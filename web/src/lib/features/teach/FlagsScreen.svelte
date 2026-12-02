<script lang="ts">
	// SCR-89 Flags and camera items (F-46; FR-100, FR-110, FR-111, NFR-37): the "camera was wrong" flags first, then the
	// missed or skipped camera items. A flag holds only the name, the sign and the item, and the page says so; no row
	// offers a video or picture. "Passed by teacher" opens SCR-90; a skipped exam item also offers "Excuse" and "Allow a
	// redo". Two tables, one card per row on a phone. No character in a table.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Table, { type CellAction, type Row } from '#lib/ui/Table.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import { itemLine, itemMark, sections, tabs, type ItemStatus } from './main.ts';
	import type { CameraItem, FlagsEvents, FlagsState } from './FlagsScreen.state.ts';

	let { state, onBack, onPass, onExcuse, onRedo, onWork, onStudents, onClassSettings, onPractice, onProgress, onSettings }: {
		state: FlagsState;
	} & FlagsEvents = $props();

	const columns = $derived([t('s87.h.student'), t('s89.h.item'), t('s88.h.act')]);
	const row = (item: CameraItem, status: ItemStatus, actions: CellAction[]) => ({
		head: item.student,
		cells: [{ marks: [{ icon: 'camera', status: 'item', text: itemLine(item) }, itemMark(status)] }, { action: actions }]
	});
	const pass = (list: 'flags' | 'items', i: number): CellAction => ({ label: t('s61.tpass'), icon: 'circle-check', onclick: () => onPass(list, i) });
	const flags: Row[] = $derived(state.flags.map((f, i) => row(f, 'flagged', [pass('flags', i)])));
	const items: Row[] = $derived(
		state.items.map((item, i) =>
			row(
				item,
				item.status,
				item.status === 'skipped' && item.work.kind === 'exam'
					? [
							{ label: t('s88b.excuse'), icon: 'circle-dashed', onclick: () => onExcuse(i) },
							{ label: t('s88b.redo'), icon: 'refresh-cw', onclick: () => onRedo(i) },
							pass('items', i)
						]
					: [pass('items', i)]
			)
		)
	);
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('s87.flags')} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} chips={[{ status: 'backed-up', text: t('chip.backedup') }]} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('results', { onWork, onStudents, onClassSettings })}>
		{#if state.flags.length || state.items.length}
			<h2>{t('s87.flags')}</h2>
			<Instruction icon="flag" text={t('s89.ins')} />
			<InlineStatus icon="shield-check" text={t('s89.only')} />
			{#if flags.length}<Table caption={t('s89.capflags', { n: flags.length })} {columns} rows={flags} />{/if}
			{#if items.length}<Table caption={t('s89.capitems', { n: items.length })} {columns} rows={items} />{/if}
		{:else}
			<EmptyState title={t('s89b.title')} icon="flag" text={t('s89b.ins')} mascot={{ pose: 'rest', line: t('s89b.bubble') }} />
		{/if}
	</SubNav>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
