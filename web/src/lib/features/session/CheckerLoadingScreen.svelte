<script lang="ts">
	// SCR-18 Getting the sign check ready (F-12, F-13; FR-45, FR-54, NFR-05, NFR-33): the camera mark says on from the
	// moment the camera may open, as the top bar does, and "Skip for now" works while it loads. If the sign check is not
	// ready in time (loadLimit in signcheck), or stops, it says so in plain words with no error code, the camera turns off, and skipping
	// becomes the main way on. In an exam (SCR-56) it says the teacher can allow a redo (FR-100), and shows no character.
	// While it loads, a line under the camera frame says the frames stay on this device (FR-42; OS-8: "device").
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InAppGuide from '#lib/ui/InAppGuide.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { skipWords, withBao } from './main.ts';
	import { failedKey, type CheckerLoadingEvents, type CheckerLoadingState } from './CheckerLoadingScreen.state.ts';

	let { state, onClose, onTryAgain, onSkip }: { state: CheckerLoadingState } & CheckerLoadingEvents = $props();
</script>

{#snippet tryAgain()}<Button kind="second" icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />{/snippet}
{#snippet bao()}<Mascot use="camera-unavailable" line={t('s18b.bubble')} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	{#if state.failed}
		<CardScreen mascot={withBao(state.header) ? bao : undefined}>
			<CameraStep label={t('btn.skip')} {...skipWords(state.header)} main onskip={onSkip} row={state.failed === 'too-old' ? undefined : tryAgain}>
				<ErrorState title={t('s18b.title')} text={t(failedKey[state.failed])} />
				<p>{t(state.header.run === 'exam' ? 's56f.msg' : 's18b.msg')}</p>
				{#if state.header.run !== 'exam'}<InAppGuide {t} />{/if}
				<Instruction icon="skip-forward" text={t(state.failed === 'too-old' ? 'cam.skiponly' : 's18b.ins')} />
			</CameraStep>
		</CardScreen>
	{:else}
		<FocusScreen>
			{#snippet media()}
				<CameraFrame state="getting-ready" text={t('s18a.title')} camera={t(state.header.cameraOff ? 'cam.off' : 'cam.on')} cameraOff={state.header.cameraOff} />
				<InlineStatus icon="shield-check" text={t('s18a.device')} />
			{/snippet}
			<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip}>
				<h2>{t('s18a.title')}</h2>
				<!-- On a first download, which can take a minute or two, Bao waits without his "Almost ready...". -->
				{#if withBao(state.header)}<Mascot use="checker-loading" line={state.downloading ? undefined : t('s18a.bubble')} />{/if}
				<Instruction icon="timer" text={t(state.downloading ? 's18a.first' : 's18a.ins')} />
			</CameraStep>
		</FocusScreen>
	{/if}
</AppFrame>

<style>
	h2,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
