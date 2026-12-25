<script lang="ts">
	// Sign Check later at its own address (S3-14a, FR-134): the camera-only run of a lesson. The holder sends a lesson that
	// is not offered home, and this page draws the camera screens.
	import { page } from '$app/state';
	import { t } from '#lib/data/text.svelte.ts';
	import { isCameraView } from '#lib/features/session/camerarun.ts';
	import CameraScreens from '#lib/features/session/CameraScreens.svelte';
	import { createSignCheckLaterHolder } from '#lib/features/session/signcheck.holder.svelte.ts';
	import Button from '#lib/ui/Button.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import StoreFailed from '../../../StoreFailed.svelte';
	import { getDeps } from '../../../wiring.ts';

	const d = getDeps();
	const holder = $derived(createSignCheckLaterHolder(d, page.params.id ?? ''));
	$effect(() => {
		void holder.start();
		return () => holder.stop();
	});
	const view = $derived(holder.view);
</script>

{#if isCameraView(view)}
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
