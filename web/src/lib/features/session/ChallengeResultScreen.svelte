<script lang="ts">
	// SCR-28 Challenge result (F-15; FR-25, FR-31, FR-35, FR-52, FR-55, FR-56): Mastered, Completed or not completed
	// yet, each said with an icon and words. Results count items ("5 of 6 right"), never a percent or a sign score. Not
	// completed yet says what completes it, never a scolding word; its title says it, so no status line repeats it.
	// With no camera step (FR-48) it draws no camera fact and no "what makes it Mastered" line, and Bao names no camera.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import RewardBurst from '#lib/ui/RewardBurst.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { ChallengeResultEvents, ChallengeResultState } from './ChallengeResultScreen.state.ts';

	let { state, onClose, onContinue, onTryAgain, onMap }: { state: ChallengeResultState } & ChallengeResultEvents =
		$props();

	const LOOK = {
		mastered: { pose: 'hooray', bubble: 's28a.bubble', title: 's28a.title', icon: 'star', tone: 'right', status: 's28a.status' },
		completed: { pose: 'almost', bubble: 's28b.bubble', title: 's28b.title', icon: 'circle-check', tone: 'right', status: 's28b.status' },
		'not-completed': { pose: 'almost', bubble: 's15a.bubble', title: 's28c.title' }
	} as const;
	const look = $derived(LOOK[state.result]);
	// "So close!" only above half; at half or less Bao says a softer line.
	const bubble = $derived(
		state.result === 'not-completed' && state.quiz.n * 2 <= state.quiz.total
			? 'bao.s28c'
			: state.result === 'completed' && state.header.noCamera
				? 's28a.bubble'
				: look.bubble
	);
	const done = $derived(state.result !== 'not-completed');
	const cam = $derived(state.camera);
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot pose={look.pose} line={t(bubble)} />{/snippet}
		<!-- Mastered is the bigger win (OS-27): its title is the burst with a star; Completed stays calm. -->
		{#if state.result === 'mastered'}
			<RewardBurst heading icon="star" word={t(look.title)} />
		{:else}
			<h2>{t(look.title)}</h2>
		{/if}
		{#if 'status' in look}<InlineStatus icon={look.icon} tone={look.tone} status={state.result} text={t(look.status)} />{/if}
		<Facts
			big
			items={[
				{ icon: 'list-checks', text: t('s28a.quiz', state.quiz) },
				...(!done
					? [{ icon: 'info', text: t('s28c.need', { n: state.need, total: state.quiz.total }) }]
					: state.header.noCamera
						? []
						: [
								{
									icon: 'camera',
									text: cam.skipped
										? t('s28b.cam', { passed: cam.passed, skipped: cam.skipped })
										: t('s28a.cam', { n: cam.passed, total: cam.total })
								}
							]),
				...(state.result === 'completed' && !state.header.noCamera ? [{ icon: 'star', text: t('s26.mastered') }] : []),
				...(state.points ? [{ icon: 'sparkles', text: t('s15b.points', { points: state.points }) }] : []),
				...(state.opened ? [{ icon: 'lock-open', text: t('s24.opened', { lesson: t(state.opened) }) }] : [])
			]}
		/>
		{#if done}
			<Instruction icon="map" text={t('s24.ins')} />
			<ActionRow>
				<Button kind="go" icon="arrow-right" label={t('btn.continue')} onclick={onContinue} />
				{#if state.result === 'completed'}
					<Button kind="second" icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
				{/if}
			</ActionRow>
		{:else}
			<Instruction icon="rotate-ccw" text={t('s28c.ins')} />
			<ActionRow>
				<Button kind="go" icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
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
