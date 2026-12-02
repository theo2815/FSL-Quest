<script lang="ts">
	// SCR-53 Class page, the student's (F-26 to F-28; FR-80, FR-81, FR-85, FR-107, FR-124, FR-125): class lessons,
	// assigned lessons and exams, each with its date and state. The section links are page links, not tabs. Not
	// downloaded yet: each item needs internet once. Leaving needs internet, so offline it is off and says so.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { publicLesson, workLine, workMark } from './main.ts';
	import type { ClassPageEvents, ClassPageState } from './ClassPageScreen.state.ts';

	let { state, onBack, onOpenWork, onLeaderboard, onResults, onLeave, onPractice, onProgress, onSettings }: {
		state: ClassPageState;
	} & ClassPageEvents = $props();

	const ICONS = { lesson: 'book-open', assigned: 'tree-palm', exam: 'list-checks' } as const;
	const chips = $derived(
		state.offline
			? [{ status: 'offline' as const, text: t('chip.offline') }]
			: state.downloaded && state.work.length
				? [{ status: 'ready-offline' as const, text: t('s52.ready') }]
				: []
	);
	const links = $derived([
		{ label: t('s53.work'), icon: 'book-open', current: true },
		...(state.leaderboard ? [{ label: t('s53.board'), icon: 'trophy', onselect: onLeaderboard }] : []),
		{ label: t('s53.results'), icon: 'clipboard-list', onselect: onResults }
	]);
</script>

{#snippet content()}
	{#if !state.downloaded}
		<Instruction icon="wifi-off" text={t('s53c.ins')} />
	{:else if state.work.length}
		<Instruction icon="play" text={t('s53.ins')} />
	{:else}
		<EmptyState title={t('s53b.title')} icon="refresh-cw" text={t('s53b.ins')} mascot={{ pose: 'rest', line: t('s53b.bubble') }} />
	{/if}
	{#if state.work.length}
		<ul>
			{#each state.work as work, i (i)}
				<li>
					<ListRow
						icon={ICONS[work.kind]}
						title={work.kind === 'assigned' ? publicLesson(work.course, work.lesson) : work.title}
						notes={[workLine(work.kind, work.status, work.date)]}
						status={state.downloaded
							? workMark(work.status)
							: { icon: 'download', tone: 'offline', status: 'not-downloaded', text: t('s10.need') }}
						off={!state.downloaded}
						onopen={state.downloaded ? () => onOpenWork(i) : undefined}
					/>
				</li>
			{/each}
		</ul>
	{/if}
	<div class="leave">
		<Button kind="warn" icon="log-out" label={t('s53.leave')} off={state.offline} onclick={onLeave} />
		{#if state.offline}<InlineStatus icon="wifi-off" status="needs-internet" text={t('s39e.need')} />{/if}
	</div>
{/snippet}

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} {chips} />
	{/snippet}
	{#snippet nav()}
		<NavTabs
			label={t('nav.label')}
			tabs={[
				{ label: t('nav.home'), icon: 'house', current: true },
				{ label: t('nav.practice'), icon: 'rotate-ccw', onselect: onPractice },
				{ label: t('nav.progress'), icon: 'trophy', onselect: onProgress },
				{ label: t('nav.settings'), icon: 'settings', onselect: onSettings }
			]}
		/>
	{/snippet}
	<InlineStatus icon="graduation-cap" text={t('s52.by', { name: state.teacher })} />
	{#if state.downloaded && state.work.length}
		<SubNav label={t('s53.sections')} {links}>{@render content()}</SubNav>
	{:else}
		{@render content()}
	{/if}
</AppFrame>

<style>
	/* The work: 1 column on a phone, 2 from a tablet (the frame's own width, so it follows the text size). */
	ul {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	@container app (min-width: 37.5em) {
		ul {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
	.leave {
		display: grid;
		justify-items: start;
		gap: var(--space-2);
	}
</style>
