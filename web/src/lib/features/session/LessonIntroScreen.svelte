<script lang="ts">
	// SCR-11 First-lesson intro (F-10; FR-33): about 30 seconds on FSL and RA 11106, the camera tips, the line that a
	// sign done another region's way may be missed, and that "Skip for now" is always there. Tap 5 of 5 to the first
	// sign card (NFR-30). The lesson's own note replaces the FSL line; with no camera step, no camera tips (FR-48).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { LessonIntroEvents, LessonIntroState } from './LessonIntroScreen.state.ts';

	let { state, onClose, onStart }: { state: LessonIntroState } & LessonIntroEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet media()}
			<SignerBox text={t('s11.video')} />
			<InlineStatus icon="timer" text={t('s11.time')} />
			<Mascot use="lesson-start" line={t('bao.lesson.start')} />
		{/snippet}
		<h2>{t('s11.title')}</h2>
		<p>{state.note ?? t('s11.fsl')}</p>
		{#if !state.header.noCamera}
			<h3>{t('s11.tips')}</h3>
			<Facts
				items={[
					{ icon: 'sparkles', text: t('s11.tip.light') },
					{ icon: 'eye', text: t('s11.tip.frame') },
					{ icon: 'map', text: t('s11.tip.region') },
					{ icon: 'skip-forward', text: t('s11.tip.skip') }
				]}
			/>
		{/if}
		<Instruction icon="play" text={t('s11.ins')} />
		<ActionRow sticky><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
	</FocusScreen>
</AppFrame>

<style>
	h2,
	h3,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	h3 {
		font: var(--weight-body) var(--text-lg) / var(--leading-tight) var(--font-display);
	}
</style>
