<script lang="ts">
	// SCR-36 Practice (F-21; FR-66 to FR-69): "Review my mistakes", shuffle, and replay of an open lesson. Practice
	// gives no points and never lowers the stars. No mistakes yet: an empty state stands where the review would be.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import Stars from '#lib/ui/Stars.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import type { PracticeEvents, PracticeState } from './PracticeScreen.state.ts';

	let { state, onReview, onShuffle, onReplay, onHome, onProgress, onSettings }: { state: PracticeState } & PracticeEvents =
		$props();

	const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup', waiting: 'chip.waiting' } as const;
	const STARS = { 1: 'stars.1', 2: 'stars.2', 3: 'stars.3' } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t('nav.practice')}
			chips={[
				...(state.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
				{ status: state.backup, text: t(BACKUP[state.backup]) }
			]}
		/>
	{/snippet}
	{#snippet nav()}
		<NavTabs
			label={t('nav.label')}
			tabs={[
				{ label: t('nav.home'), icon: 'house', onselect: onHome },
				{ label: t('nav.practice'), icon: 'rotate-ccw', current: true },
				{ label: t('nav.progress'), icon: 'trophy', onselect: onProgress },
				{ label: t('nav.settings'), icon: 'settings', onselect: onSettings }
			]}
		/>
	{/snippet}
	{#snippet side()}<InlineStatus icon="shield-check" status="safe" text={t('s36.safe')} />{/snippet}
	<h2>{t('s36.title')}</h2>
	<Instruction icon="rotate-ccw" text={t('s36.ins')} />
	{#if !state.mistakes}
		<EmptyState
			title={t('s36b.title')}
			icon="book-open"
			text={t('s36b.text')}
			mascot={{ use: 'empty-progress', line: t('s36b.bubble') }}
		/>
	{/if}
	<ul>
		{#if state.mistakes}
			<li>
				<ListRow
					icon="book-open"
					title={t('s31b.review')}
					text={t('s36.review.text', { n: state.mistakes })}
					notes={[t('s36.nopoints')]}
					onopen={onReview}
				/>
			</li>
		{/if}
		<li>
			<ListRow icon="sparkles" title={t('s36.shuffle')} text={t('s36.shuffle.text')} notes={[t('s36.nopoints')]} onopen={onShuffle} />
		</li>
	</ul>
	<h3>{t('s36.replay')}</h3>
	<ul>
		{#each state.lessons as lesson, i (lesson.name)}
			<li class="replay">
				<ListRow title={t(lesson.name)} onopen={() => onReplay(i)} />
				<Stars small count={lesson.stars} text={t(STARS[lesson.stars])} />
			</li>
		{/each}
	</ul>
	{#if state.someLocked}<InlineStatus icon="lock" tone="locked" text={t('s36.locked')} />{/if}
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	h3 {
		margin: var(--space-2) 0 0;
		font: var(--weight-strong) var(--text-lg) / var(--leading-tight) var(--font-body);
	}
	ul {
		display: grid;
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	.replay {
		display: grid;
		gap: var(--space-1);
	}
</style>
