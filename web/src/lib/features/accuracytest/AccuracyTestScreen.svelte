<script lang="ts">
	// SCR-43 Test mode (S3-20b; FR-129, FR-54): a plain tool page of the study build. The owner picks a sign and a mark,
	// runs one try, and sees the counts per sign. Counts only, never a rate (noscore); the file is saved by download.
	import { t } from '#lib/data/text.svelte.ts';
	import type { Outcome } from '#lib/data/accuracy.ts';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import Group from '#lib/ui/Group.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import type { Mark } from '#lib/ui/mark.ts';
	import type { AccuracyTestEvents, AccuracyTestState } from './AccuracyTestScreen.state.ts';
	import type { Counts } from './tally.ts';

	let { state, onBack, onPickSign, onIntent, onTry, onSave, onClear }: { state: AccuracyTestState } & AccuracyTestEvents = $props();

	const OUT: Record<Outcome, Mark> = $derived({
		matched: { icon: 'circle-check', tone: 'right', status: 'matched', text: t('s43.out.matched') },
		'not-matched': { icon: 'x', tone: 'miss', status: 'not-matched', text: t('s43.out.notMatched') },
		'cant-see': { icon: 'eye-off', status: 'cant-see', text: t('s43.out.cantSee') }
	});
	const label = (id: string) => state.signs.find((s) => s.id === id)?.label ?? id;
	const count = (mark: 'correct' | 'wrong', c: Counts) => `${t(`s43.intent.${mark}`)}: ${t('s43.count', { ...c })}`;
	const choosing = $derived(state.view === 'idle' || state.view === 'result');
	const canTry = $derived(choosing && state.signs.length > 0);
</script>

<AppFrame>
	{#snippet top()}<TopBar title={t('s43.title')} exit={{ kind: 'close', label: t('btn.back'), onclick: onBack }} />{/snippet}
	<div class="column">
		<InlineStatus icon="shield-check" status="study-only" text={t('s43.note')} />
		{#if state.view === 'problem'}
			<Instruction icon="arrow-left" text={t('s43.problem.ins')} />
			<ErrorState icon="camera-off" title={t('s43.title')} text={t('s43.problem')}>
				<ActionRow><Button kind="second" icon="arrow-left" label={t('btn.back')} onclick={onBack} /></ActionRow>
			</ErrorState>
		{:else}
			<Instruction icon="camera" text={t(state.view === 'trying' ? 's43.trying' : 's43.ins')} />
			<Group fieldset title={t('s43.sign')} icon="type">
				{#each state.signs as sign (sign.id)}
					<ChoiceRow label={sign.label} name="sign" chosen={sign.chosen} off={!choosing} onchange={() => onPickSign(sign.id)} />
				{/each}
			</Group>
			<Group fieldset title={t('s43.intent')} icon="flag">
				<ChoiceRow label={t('s43.intent.correct')} name="intent" chosen={state.intent === 'correct'} off={!choosing} onchange={() => onIntent('correct')} />
				<ChoiceRow label={t('s43.intent.wrong')} name="intent" chosen={state.intent === 'wrong'} off={!choosing} onchange={() => onIntent('wrong')} />
			</Group>
			<ActionRow><Button kind="go" icon="camera" label={t('s43.try')} off={!canTry} onclick={onTry} /></ActionRow>
			{#if state.view === 'result' && state.outcome}<InlineStatus {...OUT[state.outcome]} />{/if}
		{/if}
		<Group title={t('s43.tally')} icon="list-checks">
			{#each state.lines as line (line.sign)}
				<ListRow flat title={label(line.sign)} notes={[count('correct', line.correct), count('wrong', line.wrong)]} />
			{:else}
				<InlineStatus icon="circle-dashed" status="empty" text={t('s43.empty')} />
			{/each}
			<ActionRow fit>
				<Button kind="second" icon="download" label={t('s43.save')} onclick={onSave} />
				<Button kind="warn" icon="trash" label={t('s43.clear')} onclick={onClear} />
			</ActionRow>
			{#if state.failed}<InlineStatus icon="triangle-exclamation-point" tone="miss" status="store-failed" text={t('err.generic')} />
			{:else if state.savedName}<InlineStatus icon="circle-check" tone="right" status="saved" text={t('s43.saved', { name: state.savedName })} />{/if}
		</Group>
	</div>
</AppFrame>

<style>
	/* One column, held to a reading width on a laptop, as Settings. */
	.column {
		display: grid;
		gap: var(--space-4);
		inline-size: 100%;
		max-inline-size: 40em;
	}
</style>
