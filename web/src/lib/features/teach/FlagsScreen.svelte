<script lang="ts">
	// SCR-89 Flags and camera items (F-46; FR-100, FR-110, FR-111, NFR-37): the "camera was wrong" flags first, then the
	// missed or skipped camera items. A flag holds only the name, the sign and the item, and the page says so; no row
	// offers a video or picture. A flag says it is the student's word, with its date (OS-24). Each list is grouped by
	// student, so a name shows once in each list (audit L1141). "Passed by teacher" opens SCR-90 and is the visible button; a skipped
	// exam item also has the quiet "Excuse" and "Allow a redo", which only open their confirm (OS-2). Each button has its
	// line under it. No character here.
	import type { ComponentProps } from 'svelte';
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import type { Mark } from '#lib/ui/mark.ts';
	import { itemLine, itemMark, sections, tabs } from './main.ts';
	import type { FlagsEvents, FlagsState } from './FlagsScreen.state.ts';

	let { state, onBack, onPass, onExcuse, onRedo, onWork, onStudents, onClassSettings, onPractice, onProgress, onSettings }: {
		state: FlagsState;
	} & FlagsEvents = $props();

	type Act = NonNullable<ComponentProps<typeof ListRow>['actions']>[number];
	type Line = { student: string; title: string; status: Mark; actions: Act[] };

	/** The lines by student, in the order each student first comes. */
	function byStudent(lines: Line[]): [string, Line[]][] {
		const names = lines.map((line) => line.student).filter((name, i, all) => all.indexOf(name) === i);
		return names.map((name) => [name, lines.filter((line) => line.student === name)]);
	}

	const pass = (list: 'flags' | 'items', i: number): Act => ({
		label: t('s61.tpass'),
		icon: 'circle-check',
		kind: 'second',
		note: t('s89.pass.why'),
		onclick: () => onPass(list, i)
	});
	const flags = $derived(
		byStudent(
			state.flags.map((f, i) => ({
				student: f.student,
				title: itemLine(f),
				status: { ...itemMark('flagged'), text: t('s89.says', { date: f.date }) },
				actions: [pass('flags', i)]
			}))
		)
	);
	const items = $derived(
		byStudent(
			state.items.map((item, i) => ({
				student: item.student,
				title: itemLine(item),
				status: itemMark(item.status),
				actions: [
					pass('items', i),
					...(item.status === 'skipped' && item.work.kind === 'exam'
						? [
								{ label: t('s88b.excuse'), icon: 'eye-off', note: t('s88b.excuse.why'), onclick: () => onExcuse(i) },
								{ label: t('s88b.redo'), icon: 'refresh-cw', note: t('s88b.redo.why'), onclick: () => onRedo(i) }
							]
						: [])
				]
			}))
		)
	);
</script>

{#snippet list(caption: string, groups: [string, Line[]][])}
	<!-- A heading, so a screen reader hears which list a student's card is in. -->
	<h3 class="cap">{caption}</h3>
	{#each groups as [student, lines] (student)}
		<Group title={student} icon="user">
			{#each lines as line, l (l)}<ListRow flat title={line.title} status={line.status} actions={line.actions} />{/each}
		</Group>
	{/each}
{/snippet}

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
			{#if state.flags.length}{@render list(t('s89.capflags', { n: state.flags.length }), flags)}{/if}
			{#if state.items.length}{@render list(t('s89.capitems', { n: state.items.length }), items)}{/if}
		{:else}
			<EmptyState title={t('s89b.title')} icon="flag" text={t('s89b.ins')} mascot={{ pose: 'rest', line: t('s89b.bubble') }} />
		{/if}
	</SubNav>
</AppFrame>

<style>
	.cap {
		margin: 0;
		font: inherit;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	h2 {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
