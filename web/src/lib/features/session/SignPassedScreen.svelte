<script lang="ts">
	// SCR-21 Sign Check passed (F-12; FR-41, FR-52, FR-54, NFR-23): words and an icon, no percent; the burst plays once and is
	// the same still picture under reduced motion. It names only the sign that was asked.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import RewardBurst from '#lib/ui/RewardBurst.svelte';
	import StatusChip from '#lib/ui/StatusChip.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { countKey, skipWords } from './main.ts';
	import type { SignPassedEvents, SignPassedState } from './SignPassedScreen.state.ts';

	let { state, onClose, onNext, onSkip }: { state: SignPassedState } & SignPassedEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's12a.count'), state.count)} />
		{/snippet}
		{#snippet media()}
			<!-- Where the camera frame had its mark on the screen before. -->
			{#if state.camera === 'on'}<div class="mark"><StatusChip status="camera-on" text={t('cam.on')} /></div>{/if}
			<RewardBurst word={t('s21.word')} line={t('s21.line', { sign: state.sign.word })} />
			<Mascot use="check-passed" line={t('s21.bubble')} />
		{/snippet}
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip}>
			<Instruction icon="arrow-right" text={t('s21.ins')} />
			<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={onNext} /></ActionRow>
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	.mark {
		display: flex;
		justify-content: flex-end;
	}
</style>
