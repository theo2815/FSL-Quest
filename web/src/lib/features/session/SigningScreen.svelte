<script lang="ts">
	// SCR-20 Signing (F-12, F-13, F-14; FR-44, FR-50, FR-51, FR-54): the mirror view, the camera-on mark and the words in a
	// strip at the bottom: no guide box and no clock (owner, 2026-12-11). When the hands cannot be seen it says so
	// plainly and no try is used. The camera sits above the words on a phone and beside them on a laptop; no character
	// in or near the camera view.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Preview from '#lib/signcheck/Preview.svelte';
	import { LiveHandSkeleton, LiveHoldRing, type LiveCue, type LiveFeed } from '#lib/signcheck/index.ts';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import SessionTop from './SessionTop.svelte';
	import SignRow from './SignRow.svelte';
	import { countKey, skipWords } from './main.ts';
	import { cantSeeKey, darkBubble, type SigningEvents, type SigningState } from './SigningScreen.state.ts';

	type Props = {
		state: SigningState;
		feed?: LiveFeed | null;
		/** The feed's last cue (LH-7): the bubble and the spoken line. It names no sign (FR-41). */
		cue?: LiveCue | null;
		/** Gallery samples only: a plain backdrop in place of the camera picture, so contrast can be judged. */
		backdrop?: 'light' | 'dark';
	} & SigningEvents;
	let { state, feed = null, cue = null, backdrop, onClose, onSkip }: Props = $props();

	const sign = $derived({ sign: state.sign.word });
	// While the strip says what it cannot see, the bubble stays empty: the same line twice would only repeat it (F-482).
	// The dark room's message says what to do, so it stays until there is light (dark-room-message-1).
	const say = $derived(state.cantSee && cue?.say !== 'too-dark' ? null : (cue?.say ?? null));
	// "Nice!" comes only from the try's saved answer, never from the feed (F-457): the run sets `nice` (LH-8).
	const bubble = $derived(
		state.nice
			? { words: t('s20.live.nice'), tone: 'nice' as const, corner: cue?.corner ?? 'right' }
			: say && cue
			? say === 'hold'
				? { words: t('s20.live.hold'), tone: 'hold' as const, corner: cue.corner }
				: say === 'too-dark'
				? darkBubble()
				: { words: t(cantSeeKey[say]), tone: 'cant-see' as const, corner: cue.corner }
			: null
	);
</script>

{#snippet live()}
	{#if backdrop}<span class="backdrop {backdrop}"></span>{:else}<Preview stream={state.stream ?? null} />{/if}<LiveHandSkeleton {feed} />
{/snippet}
{#snippet ring()}<LiveHoldRing {feed} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's12a.count'), state.count)} />
		{/snippet}
		{#snippet media()}
			{#if state.camera === 'off'}
				<CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} />
			{:else}
				<!-- One frame for the signing and can't-see looks: only the strip and tag words change, so the picture never remounts (F-472). -->
				<CameraFrame
					state={state.cantSee ? 'no-hands' : 'signing'}
					text={state.cantSee ? t(cantSeeKey[state.cantSee]) : t('s20.now', sign)}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={state.cantSee ? t('cam.notry') : t('cam.try1', state.tries)}
					picture={state.stream === undefined && !backdrop ? undefined : live}
					{bubble}
					ring={feed && !state.nice ? ring : undefined}
					say={state.nice ? t('s20.live.saypassed') : feed ? (say === 'hold' ? t('s20.live.sayhold') : bubble ? bubble.words : '') : undefined}
				/>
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
				<Instruction icon="camera" text={t('s20.ins', sign)} />
			{/if}
		</CameraStep>
	</FocusScreen>
</AppFrame>

<style>
	.backdrop {
		display: block;
		block-size: 100%;
	}
	.backdrop.light {
		background: var(--c-surface);
	}
	.backdrop.dark {
		background: var(--c-text);
	}
	.word {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
