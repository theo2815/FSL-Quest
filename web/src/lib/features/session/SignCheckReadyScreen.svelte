<script lang="ts">
	// SCR-19 Sign Check, ready (F-12; FR-39, FR-50, FR-54): the sign's name and the signer's demo come first, then the
	// mirror view with a plain box as the hand guide (never a drawn hand, FR-21) and the camera-on mark. The character
	// points at the guide from outside the camera view.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { SignCheckReadyEvents, SignCheckReadyState } from './SignCheckReadyScreen.state.ts';

	let { state, onClose, onStart, onSkip }: { state: SignCheckReadyState } & SignCheckReadyEvents = $props();

	const sign = $derived({ sign: t(state.sign) });
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t('s12a.count', state.count)} />
		{/snippet}
		{#snippet media()}
			<p class="word">{t('s19.word', sign)}</p>
			<SignerBox kind="demo" text={t('s19.demo', sign)} />
		{/snippet}
		<CameraStep label={t('btn.skip')} onskip={onSkip}>
			<CameraFrame
				state="ready"
				text={t('cam.guide')}
				camera={t('cam.on')}
				mirror={t('cam.mirror')}
				tries={t('cam.try1', state.tries)}
			/>
			<Mascot use="next-step" line={t('s19.bubble')} />
			<Instruction icon="play" text={t('s19.ins')} />
			<ActionRow><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	.word {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
