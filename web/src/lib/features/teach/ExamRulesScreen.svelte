<script lang="ts">
	// SCR-83 Exam builder, time and rules (F-42; FR-92 to FR-96, FR-103, FR-130): the time limit in minutes, the open and
	// close date and time in Philippine time (and the screen says so), attempts, shuffle; "Publish". After the open time
	// the signs, the question types and the time limit are locked, with the reason; "Stop this exam for students" opens
	// SCR-84. Offline what was set stays and "Publish" is off, with the reason in words (FR-125). No character in a
	// builder. "Publish" first opens a recap sheet of what goes live; only the sheet's own "Publish" publishes, and only
	// from a new exam (audit L1079).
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
	import Sheet from '#lib/ui/Sheet.svelte';
	import { typeName, whenWords, windowShort } from './main.ts';
	import type { ExamRulesEvents, ExamRulesState } from './ExamRulesScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onPublish, onSave, onCancelExam }: { state: ExamRulesState } & ExamRulesEvents = $props();

	// svelte-ignore state_referenced_locally
	const rules = $state({ limit: screen.limit, opens: { ...screen.opens }, closes: { ...screen.closes }, attempts: screen.attempts, shuffle: screen.shuffle });

	const open = $derived(screen.status === 'open' ? screen : undefined);
	const offline = $derived(screen.status === 'offline');
	const typed = () => $state.snapshot(rules);
	// svelte-ignore state_referenced_locally
	let recap = $state(screen.status !== 'open' && !!screen.recap);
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
						{ icon: 'type', text: t('s83c.signs', { signs: open.signs.map((s) => s.word).join(', ') }) },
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
			</ActionRow>
			<!-- Under Save and on its own, so it is never read as "discard my edits" (audit L1085). Opens SCR-84 (FR-130). -->
			<ActionRow>
				<Button kind="warn" icon="x" label={t('s83c.stop')} onclick={onCancelExam} />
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
				<Button icon="eye" label={t('s79.publish')} off={offline} onclick={() => (recap = true)} />
			</ActionRow>
		{/if}
	</FocusScreen>
</AppFrame>

<!-- The recap reads the same values Publish hands over, so what the teacher checks is what goes live. -->
<Sheet open={recap} title={t('s83e.title')} onclose={() => (recap = false)}>
	<p><strong>{screen.title}</strong></p>
	<Facts
		items={[
			{ icon: 'type', text: t('s82.count', { n: screen.signs.length }) },
			{ icon: 'timer', text: t('s83c.limit', { n: rules.limit }) },
			{ icon: 'lock-open', head: t('s83.opens'), text: whenWords(rules.opens) },
			{ icon: 'lock', head: t('s83.closes'), text: whenWords(rules.closes) },
			{ icon: 'refresh-cw', head: t('s83.att'), text: rules.attempts }
		]}
	/>
	{#if windowShort(rules)}
		<InlineStatus icon="triangle-exclamation-point" tone="miss" status="window-short" text={t('s83e.short')} />
	{/if}
	<Instruction icon="eye" text={t('s83e.ins')} />
	{#snippet actions()}
		<Button icon="eye" label={t('s79.publish')} off={screen.status !== 'new'} onclick={() => onPublish(typed())} />
		<Button kind="second" label={t('btn.back')} autofocus onclick={() => (recap = false)} />
	{/snippet}
</Sheet>

<style>
	/* The exam's name on the recap, as typed. */
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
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
