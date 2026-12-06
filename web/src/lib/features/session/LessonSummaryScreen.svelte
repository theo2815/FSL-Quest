<script lang="ts">
	// SCR-24 Lesson summary (F-17; FR-55 to FR-59): the stars, the points, a new badge and what opened, on one screen.
	// A replay, or a run after a skip, says plainly that nothing new came: the best stars stay and no points are added.
	// A lesson with no camera step says so on its Mastered line, since no Sign Check was passed (FR-48).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Stars from '#lib/ui/Stars.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { LessonSummaryEvents, LessonSummaryState } from './LessonSummaryScreen.state.ts';

	let { state, onClose, onContinue, onSeeBadge }: { state: LessonSummaryState } & LessonSummaryEvents = $props();

	const n = $derived({ n: state.lesson });
	const stars = $derived(t(`stars.${state.stars}`));
	const lesson = $derived({ lesson: state.next });
	// The welcome on the next lesson's island, in the text language (CH-11F).
	const island = $derived(
		state.island && {
			arrival: t('bao.lesson.arrival', { island: t('bao.lesson.island', { n: state.island.n }), topic: state.island.topic }),
			skip: t('bao.lesson.skip'),
			arrived: state.island.arrived
		}
	);
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}
			{#if state.again}
				<!-- A replay or a run after a skip: nothing new, so no celebration. -->
			{:else if island}
				<Mascot use="lesson-completed" line={t('bao.lesson.completed')} crossing={island} />
			{:else}
				<Mascot pose="hooray" line={t('s24.bubble')} />
			{/if}
		{/snippet}
		<h2>{t(state.again ? 's24b.title' : 's24.title', n)}</h2>
		{#if state.mastered}
			<InlineStatus icon="star" tone="right" status="mastered" text={t(state.header.noCamera ? 's24c.mastered' : 's24.mastered')} />
		{/if}
		<Stars count={state.stars} text={state.again ? t('s24b.best', { stars }) : stars} />
		<Facts
			big
			items={[
				{
					icon: 'sparkles',
					text: state.points ? t('s15b.points', { points: state.points }) : t('s24b.points')
				},
				{ icon: 'award', text: state.badges?.length ? t('s24.badge', { badge: state.badges.map((b) => b.name).join(', ') }) : t('s24b.nobadge') },
				{ icon: 'lock-open', text: t(state.opened ? 's24.opened' : 's24b.noopen', lesson) },
				...(state.cardsOpened?.length ? [{ icon: 'lock-open', text: t('s24.cards', { cards: state.cardsOpened.join(', ') }) }] : [])
			]}
		/>
		<Instruction icon="map" text={t('s24.ins')} />
		<ActionRow>
			<Button kind="go" icon="arrow-right" label={t('btn.continue')} onclick={onContinue} />
			{#if state.badges?.length}<Button kind="second" icon="award" label={t('s24.see')} onclick={onSeeBadge} />{/if}
		</ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
</style>
