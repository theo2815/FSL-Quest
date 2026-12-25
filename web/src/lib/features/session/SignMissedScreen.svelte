<script lang="ts">
	// SCR-22 Sign Check missed (F-12, F-13, F-14; FR-41, FR-44, FR-52): the miss is about the sign, never the user, in
	// the warm miss colour with an icon and words, and no percent. It gives the sign's tip and one camera hint, and
	// names only the sign that was asked. After 3 misses the demo plays again with the camera off.
	import { t } from '#lib/data/text.svelte.ts';
	import { numbers } from '#lib/data/rules.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Preview from '#lib/signcheck/Preview.svelte';
	import { LiveHandSkeleton, type LiveCue, type LiveFeed } from '#lib/signcheck/index.ts';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { countKey, skipWords } from './main.ts';
	import { darkBubble } from './SigningScreen.state.ts';
	import { hintKey, type SignMissedEvents, type SignMissedState } from './SignMissedScreen.state.ts';

	let { state, feed = null, cue = null, onClose, onTryAgain, onSkip }: { state: SignMissedState; feed?: LiveFeed | null; cue?: LiveCue | null } & SignMissedEvents = $props();

	const sign = $derived({ sign: state.sign.word });
	const dark = $derived(cue?.say === 'too-dark' ? darkBubble() : null);
</script>

{#snippet live()}<Preview stream={!state.replay && state.stream ? state.stream : null} /><LiveHandSkeleton {feed} />{/snippet}
{#snippet tryAgain()}<Button kind="go" icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's12a.count'), state.count)} />
		{/snippet}
		{#snippet media()}
			{#if state.replay}
				<p class="word">{t('s19.word', sign)}</p>
				<SignerBox kind="demo" text={t('s19.demo', sign)} photoSrc={state.photoSrc} />
			{:else if state.header.cameraOff}
				<CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} />
			{:else}
				<CameraFrame
					state="ready"
					text={t('cam.guide')}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={state.only ? undefined : t('cam.try1', state.tries)}
					picture={state.stream === undefined ? undefined : live}
					bubble={dark}
					say={feed ? (dark?.words ?? '') : undefined}
				/>
			{/if}
		{/snippet}
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} onskip={onSkip} actions={!state.replay && state.only ? undefined : tryAgain}>
			{#if state.replay}
				<h2>{t('s22b.title')}</h2>
				<p>{t('s22b.msg', { n: numbers.tries.more })}</p>
				<Mascot pose="look" line={t('bao.lesson.retry')} />
				<Instruction icon="play" text={t('s22b.ins')} />
			{:else}
				<InlineStatus icon="x" tone="miss" text={t('s22.miss', sign)} />
				{#if state.tip}<Note kind="mistake" head={t('s22.tip')} text={state.tip} />{/if}
				<Note head={t('s22.hint.label')} text={t(hintKey[state.hint])} />
				<Mascot use="check-retry" line={t('bao.s22a')} />
				<Instruction icon={state.only ? 'skip-forward' : 'refresh-cw'} text={t(state.only ? 'cam.skiponly' : 's22.ins')} />
			{/if}
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	h2,
	p {
		margin: 0;
	}
	h2,
	.word {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
