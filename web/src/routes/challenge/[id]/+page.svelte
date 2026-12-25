<script lang="ts">
	// A Challenge at its own address (S2-23, F-010): the Challenge holder plays its saved run, and this page draws the
	// screen. Like a lesson, the items are not history entries (F-186).
	import { page } from '$app/state';
	import { t } from '#lib/data/text.svelte.ts';
	import { isCameraView } from '#lib/features/session/camerarun.ts';
	import CameraScreens from '#lib/features/session/CameraScreens.svelte';
	import { createChallengeHolder } from '#lib/features/session/challenge.holder.svelte.ts';
	import ChallengeResultScreen from '#lib/features/session/ChallengeResultScreen.svelte';
	import ChallengeStartScreen from '#lib/features/session/ChallengeStartScreen.svelte';
	import MatchScreen from '#lib/features/session/MatchScreen.svelte';
	import WatchPickScreen from '#lib/features/session/WatchPickScreen.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import StoreFailed from '../../StoreFailed.svelte';
	import { getDeps } from '../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createChallengeHolder(d, page.params.id ?? ''));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
	const view = $derived(holder.view);
</script>

{#if view.screen === 'start'}
	<ChallengeStartScreen state={view.state} {...view.events} />
{:else if view.screen === 'watch-pick'}
	<WatchPickScreen state={view.state} {...view.events} />
{:else if view.screen === 'match'}
	<MatchScreen state={view.state} {...view.events} />
{:else if view.screen === 'result'}
	<ChallengeResultScreen state={view.state} {...view.events} />
{:else if isCameraView(view)}
	<CameraScreens {view} />
{:else if view.screen === 'missing'}
	<ErrorState title={t('lesson.missing.title')} text={t('lesson.missing.text')}>
		<Button kind="second" label={t('btn.tohome')} onclick={() => d.nav.home()} />
	</ErrorState>
{:else if view.screen === 'store-failed'}
	<StoreFailed onTryAgain={() => void holder.start()} />
{:else}
	<p>{t('lesson.loading')}</p>
{/if}
