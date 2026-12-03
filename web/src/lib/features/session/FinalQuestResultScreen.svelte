<script lang="ts">
	// SCR-31 Final Quest result (F-16; FR-31, FR-37, FR-38, FR-52, FR-55, FR-56, FR-58, FR-60, NFR-23): passed, with the
	// burst (still under reduced motion), the points, a new badge and the certificate; or not passed, counted in items
	// with what is needed and the skips that counted, in the warm colour, never a scolding word. Never a percent.
	import { t, type TextKey } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import RewardBurst from '#lib/ui/RewardBurst.svelte';
	import Badge from '#lib/ui/Badge.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { FinalQuestResultEvents, FinalQuestResultState } from './FinalQuestResultScreen.state.ts';

	let { state, onClose, onCertificate, onTryAgain, onReview, onMap }: { state: FinalQuestResultState } & FinalQuestResultEvents =
		$props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}
			{#if state.passed}
				<Mascot use="quest-passed" line={t('s31a.bubble')} />
			{:else}
				<Mascot pose="almost" line={t('s31b.bubble')} />
			{/if}
		{/snippet}
		{#if state.passed}
			<RewardBurst icon="trophy" word={t('s21.word')} line={t('s31a.line', state.items)} />
			{#if state.badge}
				<!-- Every badge name key has its rule beside it as <name>.rule (progress.json, session.json). -->
				<Badge earned name={t(state.badge)} rule={t(`${state.badge}.rule` as TextKey)} state={t('badge.earned')} />
			{/if}
			<Facts
				big
				items={[
					...(state.points ? [{ icon: 'sparkles', text: t('s15b.points', { points: state.points }) }] : []),
					{ icon: 'graduation-cap', text: t('s31a.cert') }
				]}
			/>
			<Instruction icon="award" text={t('s31a.ins')} />
			<ActionRow>
				<Button kind="go" icon="graduation-cap" label={t('s31a.see')} onclick={onCertificate} />
			</ActionRow>
		{:else}
			<h2>{t('s31b.title')}</h2>
			<InlineStatus icon="rotate-ccw" tone="miss" status="not-passed" text={t('s31b.status')} />
			<Facts
				big
				items={[
					{ icon: 'list-checks', text: t('s31b.count', { ...state.items, need: state.need }) },
					...(state.skipped ? [{ icon: 'skip-forward', text: t('s31b.skipped', { n: state.skipped }) }] : []),
					{ icon: 'star', text: t('s31b.best') }
				]}
			/>
			<Instruction icon="refresh-cw" text={t('s31b.ins')} />
			<ActionRow>
				<Button kind="go" icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
				<Button kind="second" icon="book-open" label={t('s31b.review')} onclick={onReview} />
				<Button kind="second" icon="map" label={t('s28c.map')} onclick={onMap} />
			</ActionRow>
		{/if}
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
</style>
