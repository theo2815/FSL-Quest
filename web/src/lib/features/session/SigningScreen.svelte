<script lang="ts">
	// SCR-20 Signing (F-12, F-13, F-14; FR-44, FR-50, FR-51, FR-54): the mirror view with the hand guide, the camera-on
	// mark and the hold ring, which shows the seconds left, never a score. When the hands cannot be seen it says so
	// plainly and no try is used. The camera sits above the words on a phone and beside them on a laptop; no character
	// in or near the camera view.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Preview from '#lib/signcheck/Preview.svelte';
	import HoldRing from '#lib/ui/HoldRing.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import SessionTop from './SessionTop.svelte';
	import SignRow from './SignRow.svelte';
	import { countKey, skipWords } from './main.ts';
	import { cantSeeKey, type SigningEvents, type SigningState } from './SigningScreen.state.ts';

	let { state, onClose, onSkip }: { state: SigningState } & SigningEvents = $props();

	const sign = $derived({ sign: state.sign.word });
</script>

{#snippet live()}<Preview stream={state.stream ?? null} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's12a.count'), state.count)} />
		{/snippet}
		{#snippet media()}
			{#if state.camera === 'off'}
				<CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} />
			{:else if state.cantSee}
				<CameraFrame
					state="no-hands"
					text={t(cantSeeKey[state.cantSee])}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={t('cam.notry')}
					picture={state.stream === undefined ? undefined : live}
				/>
			{:else}
				<CameraFrame
					state="signing"
					text={t('s20.now', sign)}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={t('cam.try1', state.tries)}
					picture={state.stream === undefined ? undefined : live}
				>
					<HoldRing used={1 - state.hold.left / state.hold.window} text={t('s20.time', { s: Math.ceil(state.hold.left) })} />
				</CameraFrame>
			{/if}
			<!-- The frames stay on this device (FR-42); a line under the frame, as on SCR-18a, since a longer camera-on tag wraps. -->
			<InlineStatus icon="shield-check" text={t('s18a.device')} />
		{/snippet}
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip}>
			<p class="word">{t('s19.word', sign)}</p>
			{#if state.row}<SignRow row={state.row} />{/if}
			{#if state.cantSee}
				<Instruction icon="eye" text={t('s20b.ins')} />
			{:else}
				<Instruction icon="timer" text={t('s20.ins', sign)} />
			{/if}
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	.word {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
