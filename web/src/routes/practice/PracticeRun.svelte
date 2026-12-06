<script lang="ts">
	// What both practice set addresses draw (S2-25): the quiz screens, the end (SCR-37), or the empty state when Review
	// my mistakes has nothing in it.
	import { t } from '#lib/data/text.svelte.ts';
	import type { PracticeRunView } from '#lib/features/session/practicerun.holder.svelte.ts';
	import MatchScreen from '#lib/features/session/MatchScreen.svelte';
	import QuizResultScreen from '#lib/features/session/QuizResultScreen.svelte';
	import WatchPickScreen from '#lib/features/session/WatchPickScreen.svelte';
	import Button from '#lib/ui/Button.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';

	let { view, onList }: { view: PracticeRunView; onList: () => void } = $props();
</script>

{#if view.screen === 'watch-pick'}
	<WatchPickScreen state={view.state} {...view.events} />
{:else if view.screen === 'match'}
	<MatchScreen state={view.state} {...view.events} />
{:else if view.screen === 'end'}
	<QuizResultScreen state={view.state} {...view.events} />
{:else if view.screen === 'empty'}
	<EmptyState title={t('s36b.title')} icon="book-open" text={t('s36b.text')}>
		<Button kind="second" icon="rotate-ccw" label={t('s37.back')} onclick={onList} />
	</EmptyState>
{:else}
	<p>{t('lesson.loading')}</p>
{/if}
