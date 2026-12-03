<script lang="ts">
	// SCR-13 Quick Quiz: Watch & Pick (F-11; FR-28, FR-29, FR-52, FR-128): one tap answers; right or wrong and the right
	// answer show at once, each with an icon and words; a miss is about the sign, in a warm colour, never a scolding.
	// The options are one column on a phone, 2 x 2 when there is room. In a practice set (SCR-37) it says practice never
	// lowers the stars (FR-69). In an exam (SCR-56) it says each answer is saved (NFR-41) and that no internet changes
	// nothing (NFR-42); reopened, it says the timer kept running. One such line at most, and none in the last minute, so
	// the question comes first (audit L901). A tapped answer shows as chosen, with no right or wrong, and Next goes on;
	// it is saved as given, so it is not changed later (NFR-41).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Note from '#lib/ui/Note.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import QuizOption from '#lib/ui/QuizOption.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { countdown, countKey, withBao } from './main.ts';
	import type { WatchPickEvents, WatchPickState } from './WatchPickScreen.state.ts';

	let { state, onClose, onPick, onNext }: { state: WatchPickState } & WatchPickEvents = $props();

	const MARKS = { right: 'mark.right', miss: 'mark.notthis', answer: 'mark.answer' } as const;
	const practice = $derived(state.header.run === 'practice');
	const exam = $derived(state.header.run === 'exam');
	const lastMinute = $derived(state.header.timer && countdown(state.header.timer.left).status === 'last-minute');
	const answered = $derived(!!state.result || state.chosen !== undefined);
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's13.count'), state.count)} />
			{#if lastMinute}
				<!-- Nothing before the question in the last minute: the top bar says offline. -->
			{:else if state.resumed}
				<InlineStatus icon="rotate-ccw" status="resumed" text={t('s56g.back', { n: state.count.n })} />
			{:else if exam && state.header.offline}
				<InlineStatus icon="wifi-off" tone="offline" text={t('s56g.off')} />
			{/if}
		{/snippet}
		{#snippet media()}
			<SignerBox kind="photo" text={t(practice ? 's37.media' : 's13.media', { n: state.count.n })} />
			{#if !withBao(state.header)}
				<!-- No character while the exam's timer runs. -->
			{:else if state.result?.right}
				<Mascot use="lesson-correct" small line={t('bao.lesson.correct')} />
			{:else if state.result}
				<Mascot use="lesson-retry" line={t('bao.lesson.retry')} />
			{/if}
		{/snippet}
		{#if state.result}
			{@const answer = t(state.result.answer)}
			{#if state.result.right}
				<Note kind="right" text={t('s13.right', { answer })} />
			{:else}
				<Note kind="mistake" text={t('s13.miss', { answer })} />
			{/if}
		{:else if !answered}
			<Instruction icon="circle-question-mark" text={t('s13.ins')} />
		{/if}
		<ul>
			{#each state.options as option, i (option.label)}
				{@const chosen = state.chosen === i}
				<li>
					<QuizOption
						label={t(option.label)}
						state={option.mark ?? (answered && !chosen ? 'off' : 'rest')}
						mark={option.mark ? t(MARKS[option.mark]) : chosen ? t('mark.chosen') : undefined}
						{chosen}
						onpick={answered ? undefined : () => onPick(i)}
					/>
				</li>
			{/each}
		</ul>
		{#if practice}<InlineStatus icon="shield-check" status="safe" text={t('s36.safe')} />{/if}
		{#if exam && !state.header.offline}<InlineStatus icon="cloud-check" status="saved" text={t('s56.saved')} />{/if}
		{#if answered}
			<Instruction icon="arrow-right" text={t(exam ? 's30b.ins' : 's13.ins.next')} />
			<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={onNext} /></ActionRow>
		{/if}
	</FocusScreen>
</AppFrame>

<style>
	/* One column on a phone, 2 x 2 from a tablet (the frame's own width, so it follows the text size). */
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
</style>
