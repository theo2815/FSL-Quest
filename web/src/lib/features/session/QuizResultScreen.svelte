<script lang="ts">
	// SCR-15 Quiz result (F-11; FR-30, FR-31, FR-55, FR-57): under 60% Sign Check stays locked and the quiz can be tried
	// again; 60% or more shows the stars and points and opens Sign Check, or goes on with "Continue" in a lesson with no
	// camera step. A replay shows no points line (FR-56). The count of right answers is the quiz, not a sign score.
	// The end of a practice set (SCR-37, F-037, F-048) shows only the count, the signs that left the mistakes, and the way
	// back to Practice (FR-69).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Stars from '#lib/ui/Stars.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { QuizResultEvents, QuizResultState } from './QuizResultScreen.state.ts';

	let { state, onClose, onRetry, onReview, onGo, onPracticeList }: { state: QuizResultState } & QuizResultEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}
			{#if state.practice}
				<Mascot pose="hooray" />
			{:else if state.passed}
				<Mascot pose="hooray" line={t('s15b.bubble')} />
			{:else}
				<Mascot pose="almost" line={t('s15a.bubble')} />
			{/if}
		{/snippet}
		{#if state.practice}
			<h2>{t('s37.done')}</h2>
			<p class="score">{t('s15a.title', { right: state.right, total: state.total })}</p>
			<InlineStatus icon="check" tone="right" text={t('s37.cleared', { n: state.practice.cleared })} />
			<Instruction icon="rotate-ccw" text={t('s37.ins')} />
			<ActionRow><Button kind="go" icon="rotate-ccw" label={t('s37.back')} onclick={onPracticeList} /></ActionRow>
		{:else if state.passed}
			<h2>{t('s15a.title', { right: state.right, total: state.total })}</h2>
			<Stars big count={state.passed.stars} text={t(`stars.${state.passed.stars}`)} />
			{#if state.passed.points !== undefined}
				<Facts big items={[{ icon: 'sparkles', text: t('s15b.points', { points: state.passed.points }) }]} />
			{/if}
			{#if state.header.noCamera}
				<InlineStatus icon="check" tone="right" text={t('s15c.open')} />
				<Instruction icon="arrow-right" text={t('s15c.ins')} />
				<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.continue')} onclick={onGo} /></ActionRow>
			{:else}
				<InlineStatus icon="lock-open" tone="right" status="open" text={t('s15b.open')} />
				<Instruction icon="camera" text={t('s15b.ins')} />
				<ActionRow><Button kind="go" icon="camera" label={t('s15b.go')} onclick={onGo} /></ActionRow>
			{/if}
		{:else}
			<!-- Under 60%: a kind heading first, the score under it, smaller (OS-7; the gate FR-30 is unchanged). -->
			<h2>{t('s15a.head')}</h2>
			<p class="score">{t('s15a.title', { right: state.right, total: state.total })}</p>
			<p>{t('s15.need', { need: state.need, total: state.total })}</p>
			<InlineStatus icon="lock" tone="locked" status="locked" text={t('s15a.locked')} />
			<Instruction icon="rotate-ccw" text={t('s15a.ins')} />
			<ActionRow>
				<Button kind="go" icon="rotate-ccw" label={t('s15a.retry')} onclick={onRetry} />
				<Button kind="second" icon="book-open" label={t('s15a.review')} onclick={onReview} />
			</ActionRow>
		{/if}
	</CardScreen>
</AppFrame>

<style>
	h2,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
	.score {
		font: var(--weight-body) var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
