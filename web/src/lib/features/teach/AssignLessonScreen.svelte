<script lang="ts">
	// SCR-81 Assign a public lesson (F-41; FR-89, FR-90, FR-125): a course, a lesson of it and an optional due date. It
	// opens for students even if locked on their map, and counts for the class and for them. A lesson already given to
	// the class is off and says so; offline "Assign" is off, with the reason in words. No character in a builder.
	import { dateWords, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import Field from '#lib/ui/Field.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { COURSE_IDS, courseName } from './main.ts';
	import type { AssignLessonEvents, AssignLessonState } from './AssignLessonScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onCourse, onAssign }: { state: AssignLessonState } & AssignLessonEvents = $props();

	// svelte-ignore state_referenced_locally
	let lesson = $state(screen.lesson);
	// svelte-ignore state_referenced_locally
	let due = $state(screen.due);

	const id = $props.id();
	const offline = $derived(screen.status === 'offline');
	const INS = { pick: 's81.ins', assigned: 's81b.ins', offline: 's81c.ins' } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t('s73.assign')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={offline ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<FocusScreen wide>
		{#if offline}<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s81c.off')} />{/if}
		<Instruction icon={offline ? 'wifi-off' : 'tree-palm'} text={t(INS[screen.status])} />
		<!-- Course left, its lessons right on a laptop; one under the other on a phone (audit L1061). -->
		<div class="pick">
			<Group title={t('s81.course')} icon="tree-palm" fieldset>
				{#each COURSE_IDS as course (course)}
					<ChoiceRow label={courseName(course)} name="{id}-course" chosen={course === screen.course} onchange={() => onCourse(course)} />
				{/each}
			</Group>
			<Group title={t('s81.lesson')} icon="book-open" fieldset>
				{#each screen.lessons as { n, assigned } (n)}
					<ChoiceRow
						label={t('s81.l', { n })}
						name="{id}-lesson"
						chosen={n === lesson}
						off={!!assigned}
						sub={assigned ? { icon: 'circle-check', status: 'assigned', text: t('s81b.already.d', { date: assigned }) } : undefined}
						onchange={() => (lesson = n)}
					/>
				{/each}
			</Group>
		</div>
		<Field label={t('s79.due')} kind="date" bind:value={due} words={dateWords(due)} hint={t('s79.duehint')} />
		<Facts
			items={[
				{ icon: 'lock-open', text: t('s81.opens') },
				{ icon: 'star', text: t('s81.counts') }
			]}
		/>
		<ActionRow><Button icon="check" label={t('s81.btn')} off={offline} onclick={() => onAssign(lesson, due)} /></ActionRow>
	</FocusScreen>
</AppFrame>

<style>
	.pick {
		display: grid;
		gap: var(--space-4);
		align-items: start;
	}
	@container app (min-width: 37.5em) {
		.pick {
			grid-template-columns: repeat(2, minmax(0, 1fr));
		}
	}
</style>
