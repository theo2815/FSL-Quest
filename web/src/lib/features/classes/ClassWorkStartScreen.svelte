<script lang="ts">
	// SCR-54 Class work start (F-27; FR-84, FR-85, FR-88, FR-90): a class lesson shows the teacher's note first, as
	// typed; an assigned public lesson says it opens even though it is locked on the student's own map.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { publicLesson, workLine } from './main.ts';
	import type { ClassWorkStartEvents, ClassWorkStartState } from './ClassWorkStartScreen.state.ts';

	let { state, onClose, onStart }: { state: ClassWorkStartState } & ClassWorkStartEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'close', label: t('lesson.close'), onclick: onClose }} />
	{/snippet}
	<CardScreen>
		{#snippet mascot()}
			<Mascot pose="look" line={t(state.kind === 'lesson' ? 's54.bubble' : 's54b.bubble')} />
		{/snippet}
		{#if state.kind === 'lesson'}
			<h2>{state.title}</h2>
			<InlineStatus icon="book-open" text={workLine('lesson', 'not-started', state.due)} />
			{#if state.note}<Note kind="teacher" head={t('s54.note.h')} text={state.note} />{/if}
			<Facts
				items={[
					{ icon: 'list-checks', text: t('s54.signs', { n: state.signs }) },
					{ icon: 'skip-forward', text: t('s54.skip') }
				]}
			/>
		{:else}
			<h2>{publicLesson(state.course, state.lesson)}</h2>
			<InlineStatus icon="lock-open" status="opened" text={t('s54b.open')} />
			<Facts
				items={[
					{ icon: 'map', text: t('s54b.msg') },
					{ icon: 'star', text: t('s54b.counts') },
					{ icon: 'timer', text: t('s54b.due', { date: state.due }) }
				]}
			/>
		{/if}
		<Instruction icon="play" text={t('s54.ins')} />
		<ActionRow><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
