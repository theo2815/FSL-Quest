<script lang="ts">
	// A Final Quest at its own address (S2-23, F-010): the Final Quest holder plays its saved run, and this page draws the
	// screen. Like a lesson, the items are not history entries (F-186).
	import { page } from '$app/state';
	import { t } from '#lib/data/text.svelte.ts';
	import { isCameraView } from '#lib/features/session/camerarun.ts';
	import CameraScreens from '#lib/features/session/CameraScreens.svelte';
	import { createFinalQuestHolder } from '#lib/features/session/finalquest.holder.svelte.ts';
	import FinalQuestResultScreen from '#lib/features/session/FinalQuestResultScreen.svelte';
	import FinalQuestStartScreen from '#lib/features/session/FinalQuestStartScreen.svelte';
	import MatchScreen from '#lib/features/session/MatchScreen.svelte';
	import WatchPickScreen from '#lib/features/session/WatchPickScreen.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import StoreFailed from '../../StoreFailed.svelte';
	import { getDeps } from '../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createFinalQuestHolder(d, page.params.id ?? ''));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
	const view = $derived(holder.view);
</script>

{#if view.screen === 'start'}
	<FinalQuestStartScreen state={view.state} {...view.events} />
{:else if view.screen === 'watch-pick'}
	<WatchPickScreen state={view.state} {...view.events} />
{:else if view.screen === 'match'}
	<MatchScreen state={view.state} {...view.events} />
{:else if view.screen === 'result'}
	<FinalQuestResultScreen state={view.state} {...view.events} />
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
