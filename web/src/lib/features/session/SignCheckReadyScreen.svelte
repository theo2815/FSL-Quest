<script lang="ts">
	// SCR-19 Sign Check, ready (F-12; FR-39, FR-50, FR-54): the sign's name and the signer's demo come first, then the
	// mirror view with the guide words in its bottom strip and the camera-on mark (no drawn hand that teaches or shows a
	// sign, FR-21; the user's own tracked hand may be drawn, FR-135). The character
	// points at the guide from outside the camera view. An exam item (SCR-56) says its 3 tries first and shows no
	// character (FR-101); a redo (SCR-62) is that one item only, with no count, and the new result replaces the skip; if
	// it does not pass, the better of the two results stays, and the screen says so before Start (FR-100).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Preview from '#lib/signcheck/Preview.svelte';
	import { LiveHandSkeleton, type LiveCue, type LiveFeed } from '#lib/signcheck/index.ts';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Note from '#lib/ui/Note.svelte';
	import SessionTop from './SessionTop.svelte';
	import SignRow from './SignRow.svelte';
	import { countKey, skipWords, withBao } from './main.ts';
	import { darkBubble } from './SigningScreen.state.ts';
	import type { SignCheckReadyEvents, SignCheckReadyState } from './SignCheckReadyScreen.state.ts';

	let { state, feed = null, cue = null, onClose, onStart, onSkip }: { state: SignCheckReadyState; feed?: LiveFeed | null; cue?: LiveCue | null } & SignCheckReadyEvents = $props();

	// Signs in a row show all their signs, in order, in the word line and the demo.
	const sign = $derived({ sign: state.row ? state.row.map((r) => r.sign).join(', ') : state.sign.word });
	const dark = $derived(cue?.say === 'too-dark' ? darkBubble() : null);
</script>

{#snippet live()}<Preview stream={state.stream ?? null} /><LiveHandSkeleton {feed} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			{#if state.header.run !== 'redo'}
				<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's12a.count'), state.count)} />
			{/if}
		{/snippet}
		{#snippet media()}
			<p class="word">{t(state.row ? 's27.word' : 's19.word', { ...sign, signs: sign.sign })}</p>
			<SignerBox kind="demo" text={t('s19.demo', sign)} photoSrc={state.photoSrc} />
		{/snippet}
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip}>
			{#if state.header.run === 'redo'}
				<InlineStatus icon="refresh-cw" status="redo" text={t('s62.only', { n: state.count.n })} />
				<InlineStatus icon="timer" text={t('s62.notimer')} />
				<InlineStatus icon="trophy" text={t('s62.better')} />
			{/if}
			{#if state.header.cameraOff}
				<CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} />
			{:else}
				<CameraFrame
					state={state.handsSeen ? 'hands-seen' : 'ready'}
					text={t(state.handsSeen ? 'cam.handsSeen' : 'cam.guide')}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={t('cam.try1', state.tries)}
					picture={state.stream === undefined ? undefined : live}
					bubble={dark}
					say={feed ? (dark?.words ?? '') : undefined}
				/>
			{/if}
			{#if state.row}
				<SignRow row={state.row} />
				<InlineStatus icon="info" text={t('s27.each')} />
			{/if}
			{#if state.header.run === 'exam'}<Note text={t('s56b.note')} />{/if}
			{#if withBao(state.header)}<Mascot use="next-step" line={t('s19.bubble')} />{/if}
			{#if state.row}
				<Instruction icon="play" text={t('s27.ins', { n: state.row.length })} />
			{:else}
				<Instruction icon="play" text={t('s19.ins')} />
			{/if}
			{#snippet actions()}<Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} />{/snippet}
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	.word {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
