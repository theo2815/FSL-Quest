<script lang="ts">
	// SCR-20 Signing (F-12, F-13, F-14; FR-44, FR-50, FR-51, FR-54): the mirror view, the camera-on mark and the words in a
	// strip at the bottom: no guide box and no clock (owner, 2026-12-11). When the hands cannot be seen it says so
	// plainly and no try is used. The camera sits above the words on a phone and beside them on a laptop; no character
	// in or near the camera view.
	import { onMount } from 'svelte';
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
	let { state: screen, feed = null, cue = null, backdrop, onClose, onSkip }: Props = $props();

	let cam = $state<HTMLElement>();
	let bar = $state(0);
	// With big text on a small phone the picture is below the first screenful, so the screen opens at it, once (NFR-25).
	// Only while Skip is pinned: elsewhere the move could take Skip out of view. A jump, never a glide: the try is
	// already running. The picture's top goes to the top, so a picture that grows with its words stays in view.
	onMount(() => {
		const at = cam?.getBoundingClientRect();
		if (bar && at && (at.top < 0 || at.bottom > innerHeight - bar)) cam?.scrollIntoView({ behavior: 'instant' });
	});

	const sign = $derived({ sign: screen.sign.word });
	// While the strip says what it cannot see, the bubble stays empty: the same line twice would only repeat it (F-482).
	// The dark room's message says what to do, so it stays until there is light (dark-room-message-1).
	const say = $derived(screen.cantSee && cue?.say !== 'too-dark' ? null : (cue?.say ?? null));
	// "Nice!" comes only from the try's saved answer, never from the feed (F-457): the run sets `nice` (LH-8).
	const bubble = $derived(
		screen.nice
			? { words: t('s20.live.nice'), tone: 'nice' as const, corner: cue?.corner ?? 'right' }
			: say && cue
			? say === 'hold' || say === 'move'
				? { words: t(say === 'hold' ? 's20.live.hold' : 's20.live.move'), tone: 'hold' as const, corner: cue.corner }
				: say === 'too-dark'
				? darkBubble()
				: { words: t(cantSeeKey[say]), tone: 'cant-see' as const, corner: cue.corner }
			: null
	);
</script>

{#snippet live()}
	{#if backdrop}<span class="backdrop {backdrop}"></span>{:else}<Preview stream={screen.stream ?? null} />{/if}<LiveHandSkeleton {feed} />
{/snippet}
{#snippet ring()}<LiveHoldRing {feed} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={screen.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={screen.count.n} max={screen.count.total} text={t(countKey(screen.header, 's12a.count'), screen.count)} />
		{/snippet}
		{#snippet media()}
			{#if screen.camera === 'off'}
				<CameraFrame bind:el={cam} state="off" text={t('s16.f3')} camera={t('cam.off')} />
			{:else}
				<!-- One frame for the signing and can't-see looks: only the strip and tag words change, so the picture never remounts (F-472). -->
				<CameraFrame
					bind:el={cam}
					state={screen.cantSee ? 'no-hands' : 'signing'}
					text={screen.cantSee ? t(cantSeeKey[screen.cantSee]) : t('s20.now', sign)}
					camera={t('cam.on')}
					mirror={t('cam.mirror')}
					tries={screen.cantSee ? t('cam.notry') : t('cam.try1', screen.tries)}
					picture={screen.stream === undefined && !backdrop ? undefined : live}
					{bubble}
					ring={feed && !screen.nice ? ring : undefined}
					say={screen.nice ? t('s20.live.saypassed') : feed ? (say === 'hold' ? t('s20.live.sayhold') : say === 'move' ? t('s20.live.saymove') : bubble ? bubble.words : '') : undefined}
				/>
			{/if}
			<!-- The frames stay on this device (FR-42); a line under the frame, as on SCR-18a, since a longer camera-on tag wraps. -->
			<InlineStatus icon="shield-check" text={t('s18a.device')} />
		{/snippet}
		<CameraStep bind:height={bar} label={t('btn.skip')} {...skipWords(screen.header)} onskip={onSkip}>
			<p class="word">{t('s19.word', sign)}</p>
			{#if screen.row}<SignRow row={screen.row} />{/if}
			{#if screen.cantSee}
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
