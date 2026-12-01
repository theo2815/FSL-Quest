<script lang="ts">
	// SCR-16 Camera permission (F-13, F-14; FR-42, FR-46, FR-54): the first camera step only. It says in plain words
	// that the video stays on the device and is never saved or sent, then the user asks for the camera. No camera is
	// called here: "Turn on the camera" only reports the event. "Skip for now" is always there (FR-45).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { skipWords } from './main.ts';
	import type { CameraPermissionEvents, CameraPermissionState } from './CameraPermissionScreen.state.ts';

	let { state, onClose, onTurnOn, onSkip }: { state: CameraPermissionState } & CameraPermissionEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip}>
			<h2>{t('s16.title')}</h2>
			<Facts
				items={[
					{ icon: 'shield-check', text: t('s16.f1') },
					{ icon: 'camera', text: t('s16.f2') },
					{ icon: 'skip-forward', text: t('s16.f3') }
				]}
			/>
			<Instruction icon="camera" text={t('s16.ins')} />
			<ActionRow><Button kind="go" icon="camera" label={t('s16.on')} onclick={onTurnOn} /></ActionRow>
		</CameraStep>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
