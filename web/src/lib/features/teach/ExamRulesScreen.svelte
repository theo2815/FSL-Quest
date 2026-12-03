<script lang="ts">
	// SCR-83 Exam builder, time and rules (F-42; FR-92 to FR-96, FR-103, FR-130): the time limit in minutes, the open and
	// close date and time in Philippine time (and the screen says so), attempts, shuffle; "Publish". After the open time
	// the signs, the question types and the time limit are locked, with the reason; "Cancel exam" opens SCR-84. Offline
	// what was set stays and "Publish" is off, with the reason in words (FR-125). No character in a builder.
	import { dateWords, oneLine, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import Field from '#lib/ui/Field.svelte';
	import Group from '#lib/ui/Group.svelte';
	import Switch from '#lib/ui/Switch.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { typeName } from './main.ts';
	import type { ExamRulesEvents, ExamRulesState } from './ExamRulesScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onPublish, onSave, onCancelExam }: { state: ExamRulesState } & ExamRulesEvents = $props();

	// svelte-ignore state_referenced_locally
	const rules = $state({ limit: screen.limit, opens: { ...screen.opens }, closes: { ...screen.closes }, attempts: screen.attempts, shuffle: screen.shuffle });

	const open = $derived(screen.status === 'open' ? screen : undefined);
	const offline = $derived(screen.status === 'offline');
	const typed = () => $state.snapshot(rules);
</script>

{#snippet when(title: string, at: { date: string; time: string }, error?: string)}
	<Group {title} icon="timer" fieldset>
		<div class="when">
			<Field label={t('s83.date')} kind="date" bind:value={at.date} words={dateWords(at.date)} {error} left />
			<Field label={t('s83.time')} kind="time" bind:value={at.time} />
		</div>
	</Group>
{/snippet}

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t(open ? 's83c.title' : 's73.newexam')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={open ? [{ status: 'backed-up', text: t('chip.backedup') }] : offline ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<FocusScreen>
		{#snippet head()}<p class="step">{open ? open.title : t('s83.step')}</p>{/snippet}
		{#if open}
			<InlineStatus icon="lock-open" status="open" text={t('s83c.open', { date: oneLine(open.closesAt) })} />
			<Group title={t('mark.locked')} icon="lock">
				<InlineStatus icon="lock" tone="locked" status="locked" text={t('s83c.lockwhy')} />
				<Facts
					items={[
						{ icon: 'type', text: t('s83c.signs', { signs: open.signs.map((s) => t(s)).join(', ') }) },
						{ icon: 'list-checks', text: t('s83c.types', { types: open.types.map(typeName).join(', ') }) },
						{ icon: 'timer', text: t('s83c.limit', { n: screen.limit }) }
					]}
				/>
			</Group>
			<Instruction icon="pencil" text={t('s83c.ins')} />
			{@render when(t('s83.closes'), rules.closes)}
			<Field label={t('s83.att')} kind="number" bind:value={rules.attempts} min={1} max={10} hint={t('s83.atthint')} />
			<ActionRow>
				<Button icon="check" label={t('s83c.save')} onclick={() => onSave(typed())} />
				<Button kind="warn" icon="x" label={t('s83c.cancel')} onclick={onCancelExam} />
			</ActionRow>
		{:else}
			{#if screen.status === 'new'}<Instruction icon="timer" text={t('s83.ins')} />{/if}
			{#if screen.status === 'close-before-open'}<Instruction icon="pencil" text={t('s83b.ins')} />{/if}
			<Field label={t('s83.limit')} kind="number" bind:value={rules.limit} min={1} max={180} hint={t('s83.limithint')} />
			{@render when(t('s83.opens'), rules.opens)}
			{@render when(t('s83.closes'), rules.closes, screen.status === 'close-before-open' ? t('s83b.err') : undefined)}
			<InlineStatus icon="globe" text={t('s83.tz')} />
			<Field label={t('s83.att')} kind="number" bind:value={rules.attempts} min={1} max={10} hint={t('s83.atthint')} />
			<Switch label={t('s83.shuffle')} text={t('s83.shuffle.text')} bind:on={rules.shuffle} onWord={t('mark.on')} offWord={t('mark.off')} />
			{#if offline}
				<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s83d.off')} />
				<Instruction icon="wifi-off" text={t('s83d.ins')} />
			{:else}
				<InlineStatus icon="download" text={t('s83.dl')} />
			{/if}
			<ActionRow>
				<Button icon="eye" label={t('s79.publish')} off={offline} onclick={() => onPublish(typed())} />
			</ActionRow>
		{/if}
	</FocusScreen>
</AppFrame>

<style>
	.step {
		margin: 0;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
		overflow-wrap: anywhere;
	}
	/* The date and the time side by side when there is room, one under the other when not. */
	.when {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(100%, 10rem), 1fr));
		gap: var(--space-3);
	}
</style>
