<script lang="ts">
	// SCR-55 Exam start (F-28; FR-93, FR-94, FR-96, FR-99, FR-104, FR-130): the title, the time limit, the attempts, the
	// close time and, before Start, that a skipped camera item counts as not passed until the teacher looks. Start only
	// while it is open. No character from here to the end of the timer.
	import { oneLine, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Note from '#lib/ui/Note.svelte';
	import ResultLine from '#lib/ui/ResultLine.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ExamStartEvents, ExamStartState } from './ExamStartScreen.state.ts';

	let { state, onBack, onStart, onReview, onCheck }: { state: ExamStartState } & ExamStartEvents = $props();
	const date = $derived({ date: oneLine(state.date) });
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={state.className}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={state.offline ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<CardScreen>
		<h2>{state.title}</h2>
		{#if state.status === 'open'}
			<InlineStatus icon="lock-open" status="open" text={t('s55.open', date)} />
			<!-- The three facts lead, bigger (OS-18: "bigger facts only", no "Ready?" step); the skip rule stands apart. -->
			<Facts
				big
				items={[
					{ icon: 'timer', text: t('s55.time', { n: state.minutes }) },
					{ icon: 'list-checks', text: t('s55.items', { n: state.items }) },
					{ icon: 'refresh-cw', text: t('s55.att', { n: state.attempts.used + 1, total: state.attempts.allowed }) }
				]}
			/>
			<Note text={t('s55.skip')} />
			<Facts items={[{ icon: 'smartphone', text: t('s55.offline') }]} />
			<Instruction icon="play" text={t('s55.ins')} />
			<ActionRow><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
		{:else if state.status === 'not-open'}
			<InlineStatus icon="lock" tone="locked" status="not-open" text={t('s55b.when', date)} />
			<InlineStatus icon="download" status="downloaded" text={t('s55b.ready')} />
			<Instruction icon="timer" text={t('s55b.ins')} />
			<ActionRow>
				<Button kind="go" icon="lock" label={t('btn.start')} off />
				<Button kind="quiet" icon="arrow-left" label={t('s57.back')} onclick={onBack} />
			</ActionRow>
		{:else if state.status === 'not-downloaded'}
			<ErrorState icon="wifi-off" title={t('s55c.title')} text={t('s55c.msg')} />
			<Instruction icon="wifi-off" text={t('s55c.ins')} />
			<ActionRow><Button kind="quiet" icon="refresh-cw" label={t('s55c.check')} onclick={onCheck} /></ActionRow>
		{:else if state.status === 'cancelled'}
			<InlineStatus icon="x" status="cancelled" text={t('s55d.status')} />
			<p>{t('s55d.msg')}</p>
			<Instruction icon="arrow-left" text={t('s55d.ins')} />
			<ActionRow><Button kind="second" icon="arrow-left" label={t('s57.back')} onclick={onBack} /></ActionRow>
		{:else}
			<InlineStatus icon="lock" tone="locked" status="closed" text={t('s55e.closed', date)} />
			{#if state.best}<ResultLine small text={t('s57.res', state.best)} />{/if}
			<InlineStatus
				icon="refresh-cw"
				status="no-attempts"
				text={t('s55e.att', { n: state.attempts.used, total: state.attempts.allowed })}
			/>
			<Instruction icon="clipboard-list" text={t('s55e.ins')} />
			<ActionRow><Button kind="go" icon="clipboard-list" label={t('s55e.see')} onclick={onReview} /></ActionRow>
		{/if}
	</CardScreen>
</AppFrame>

<style>
	h2,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
