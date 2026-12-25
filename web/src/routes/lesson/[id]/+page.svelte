<script lang="ts">
	// A lesson at its own address (S2-10, F-010): the lesson holder plays its saved run, and this page draws the screen.
	// The steps are not history entries: the browser's Back leaves the page as a close does, and the run is already
	// saved, so nothing is asked (F-186).
	import { page } from '$app/state';
	import { t } from '#lib/data/text.svelte.ts';
	import { isCameraView } from '#lib/features/session/camerarun.ts';
	import CameraScreens from '#lib/features/session/CameraScreens.svelte';
	import { createLessonHolder } from '#lib/features/session/lesson.holder.svelte.ts';
	import LearnScreen from '#lib/features/session/LearnScreen.svelte';
	import LessonIntroScreen from '#lib/features/session/LessonIntroScreen.svelte';
	import LessonSummaryScreen from '#lib/features/session/LessonSummaryScreen.svelte';
	import MatchScreen from '#lib/features/session/MatchScreen.svelte';
	import NewBadgeSheet from '#lib/features/session/NewBadgeSheet.svelte';
	import QuizResultScreen from '#lib/features/session/QuizResultScreen.svelte';
	import SkippedScreen from '#lib/features/session/SkippedScreen.svelte';
	import WatchPickScreen from '#lib/features/session/WatchPickScreen.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import StoreFailed from '../../StoreFailed.svelte';
	import { getDeps } from '../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createLessonHolder(d, page.params.id ?? ''));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
	const view = $derived(holder.view);
</script>

{#if view.screen === 'intro'}
	<LessonIntroScreen state={view.state} {...view.events} />
{:else if view.screen === 'learn'}
	<LearnScreen state={view.state} {...view.events} />
{:else if view.screen === 'watch-pick'}
	<WatchPickScreen state={view.state} {...view.events} />
{:else if view.screen === 'match'}
	<MatchScreen state={view.state} {...view.events} />
{:else if view.screen === 'quiz-result'}
	<QuizResultScreen state={view.state} {...view.events} />
{:else if isCameraView(view)}
	<CameraScreens {view} />
{:else if view.screen === 'skipped'}
	<SkippedScreen state={view.state} {...view.events} />
{:else if view.screen === 'summary'}
	<LessonSummaryScreen state={view.state} {...view.events} />
	{#if view.sheet}<NewBadgeSheet state={view.sheet.state} {...view.sheet.events} />{/if}
{:else if view.screen === 'missing'}
	<ErrorState title={t('lesson.missing.title')} text={t('lesson.missing.text')}>
		<Button kind="second" label={t('btn.tohome')} onclick={() => d.nav.home()} />
	</ErrorState>
{:else if view.screen === 'store-failed'}
	<StoreFailed onTryAgain={() => void holder.start()} />
{:else}
	<p>{t('lesson.loading')}</p>
{/if}
