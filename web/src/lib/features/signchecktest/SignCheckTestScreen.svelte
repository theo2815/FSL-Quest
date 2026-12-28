<script lang="ts">
	// The Sign Check test page (sign-check-test-page): every camera letter one tap away, on one laptop screen, and on a
	// phone the camera, the result and Next letter together. The camera frame, ring, drawn hand and reason words are the
	// lesson's own. Counts only, never a rate. No lesson runs here, so there is no step to skip: Back is always there.
	import type { SignId } from '#lib/core/ids.ts';
	import { t, type TextKey } from '#lib/data/text.svelte.ts';
	import { LiveHandSkeleton, LiveHoldRing, type CheckerFailure } from '#lib/signcheck/index.ts';
	import Preview from '#lib/signcheck/Preview.svelte';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import Button from '#lib/ui/Button.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import { inAppBrowser } from '#lib/ui/inapp.ts';
	import InAppGuide from '#lib/ui/InAppGuide.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Select from '#lib/ui/Select.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import { letterOf, noCameraYet, rowOf, type Why } from './counts.ts';
	import { reasonShown, type Outcome } from './outcome.ts';
	import type { SignCheckTestEvents, SignCheckTestState } from './SignCheckTestScreen.state.ts';
	import { w } from './words.ts';

	let { state, onBack, onPick, onAgain, onNext, onTurnOff, onWrong, onSigned, onCopy, onClear }: { state: SignCheckTestState } & SignCheckTestEvents = $props();

	// The landed words of the lesson's camera screens (SCR-17, SCR-18b, SCR-20b, SCR-22).
	const WHY: Record<Why, TextKey> = {
		'no-hand': 's20b.alert.nohand',
		'partly-out': 's20b.alert.partlyout',
		'too-dark': 's20b.alert.toodark',
		'too-far': 's20b.alert.toofar',
		light: 's22.hint.light',
		distance: 's22.hint.distance',
		slower: 's22.hint.slower',
		move: 's22.hint.move'
	};
	// On a phone the way is the settings: its browser shows no camera icon to tap once the camera is refused.
	const touch = globalThis.matchMedia?.('(pointer: coarse)').matches ?? false;
	const PROBLEM: Record<CheckerFailure, [title: TextKey, text: TextKey]> = {
		refused: ['s17a.title', touch ? 's17b.msg.blocked' : 's17.web'],
		blocked: ['s17a.title', 's17b.msg.blocked'],
		missing: ['s17b.title', 's17b.msg'],
		'in-use': ['s17c.title', 's17b.msg.inuse'],
		load: ['s18b.title', 's18b.failed.load'],
		'too-old': ['s18b.title', 's18b.failed.tooold'],
		stopped: ['s18b.title', 's18b.failed.stopped']
	};
	// In a browser inside another app the guide stands in for these fixes, as on the lesson's screen (SCR-17).
	const NO_FIX: ReadonlySet<CheckerFailure> = new Set(['refused', 'blocked', 'missing']);

	// The four answers and a wrong try the camera never saw. Each names only the letter asked for (FR-41). good: the check did
	// what it should, so a refused wrong sign looks like a pass; bad: it did not; open: nothing was tested.
	const RESULT: Record<Outcome, { look: 'good' | 'bad' | 'open'; icon: string; title: () => string; line: () => string }> = {
		matched: { look: 'good', icon: 'circle-check', title: () => t('s21.bubble'), line: () => t('s21.line', sign) },
		missed: { look: 'bad', icon: 'x', title: () => w('sctest.missed'), line: () => w('sctest.missedLine', sign) },
		refused: { look: 'good', icon: 'circle-check', title: () => w('sctest.refused'), line: () => w('sctest.refusedLine', sign) },
		accepted: { look: 'bad', icon: 'triangle-exclamation-point', title: () => w('sctest.accepted'), line: () => w('sctest.acceptedLine', sign) },
		unseen: { look: 'open', icon: 'eye-off', title: () => w('sctest.unseen'), line: () => w('sctest.unseenLine') }
	};
	const result = $derived(state.phase === 'result' && state.outcome ? RESULT[state.outcome] : null);
	const reason = $derived(state.outcome && reasonShown(state.outcome, state.why));
	const noCamera = $derived(noCameraYet(state.letters, state.signs));
	const goLabel = $derived(t(state.phase === 'idle' ? 'btn.start' : 'btn.tryagain'));

	const busy = $derived(state.phase === 'opening' || state.phase === 'trying');
	const sign = $derived({ sign: state.sign.name });
	// The live words of the signing screen (SCR-20), only while a try runs; the dark room's message whenever the camera is on.
	const say = $derived(state.phase === 'trying' || state.cue.say === 'too-dark' ? state.cue.say : null);
	const bubble = $derived(
		say === null
			? null
			: say === 'too-dark'
			? { words: t('cam.dark'), tone: 'dark' as const, corner: 'left' as const }
			: { words: t(say === 'hold' ? 's20.live.hold' : say === 'move' ? 's20.live.move' : WHY[say]), tone: say === 'hold' || say === 'move' ? ('hold' as const) : ('cant-see' as const), corner: state.cue.corner }
	);
	const wrongRows = $derived(state.counts.rows.filter((r) => r.signed !== r.asked));
	const signedOptions = $derived([{ value: '', text: w('sctest.signedNone') }, ...state.letters.filter((id) => id !== state.asked || id === state.signed).map((id) => ({ value: id, text: letterOf(id) }))]);
	const tally = (id: SignId) => {
		const r = rowOf(state.counts, id, id);
		return r && `${r.matched}/${r.tries}`;
	};

	let stage: HTMLElement | undefined;
	// On a phone the letters are under the camera: the tap brings the camera back into view.
	function pick(id: SignId) {
		onPick(id);
		stage?.scrollIntoView({ block: 'nearest' });
	}
</script>

<svelte:head><title>{w('sctest.title')}</title></svelte:head>

{#snippet live()}<Preview stream={state.stream} /><LiveHandSkeleton feed={state.feed} />{/snippet}
{#snippet ring()}<LiveHoldRing feed={state.feed} />{/snippet}

<AppFrame>
	{#snippet top()}<TopBar title={w('sctest.title')} exit={{ kind: 'close', label: t('btn.back'), onclick: onBack }} />{/snippet}
	{#if state.phase === 'problem'}<InAppGuide {t} />{:else if state.phase === 'idle'}<InAppGuide {t} brief />{/if}
	<div class="page">
		<section class="stage" bind:this={stage} aria-label={state.sign.name}>
			<div class="camera">
				<!-- The picture shows as soon as the camera opens: the first download can take a minute on a phone. -->
				{#if state.phase === 'opening' && !state.stream}
					<CameraFrame state="getting-ready" text={t('s18a.title')} camera={t(state.cameraOn ? 'cam.on' : 'cam.off')} cameraOff={!state.cameraOn} />
				{:else if !state.cameraOn}
					<CameraFrame state="off" text={w('sctest.start')} camera={t('cam.off')} />
				{:else}
					<CameraFrame
						state={state.phase === 'trying' ? 'signing' : 'ready'}
						text={state.phase === 'opening' ? t('s18a.title') : state.phase !== 'trying' ? t('cam.guide') : state.wrong ? w('sctest.wrongNow', sign) : t('s20.now', sign)}
						camera={t('cam.on')}
						mirror={t('cam.mirror')}
						picture={live}
						{bubble}
						ring={state.phase === 'trying' ? ring : undefined}
						say={say === 'hold' ? t('s20.live.sayhold') : say === 'move' ? t('s20.live.saymove') : (bubble?.words ?? '')}
					/>
				{/if}
			</div>
			<div class="photo"><SignerBox kind="demo" text={t('s19.demo', sign)} photoSrc={state.sign.photoSrc} /></div>
			<div class="band {result?.look}" role="status" data-result={state.phase === 'result' ? (state.why ?? 'matched') : state.phase} data-outcome={result && state.outcome}>
				{#if !result}<p class="name">{state.sign.name}</p>{/if}
				{#if result}
					<InlineStatus icon={result.icon} status={state.outcome ?? undefined} text={result.title()} />
					{#if reason}<p>{t(WHY[reason])}</p>{/if}
					<p>{result.line()}</p>
				{:else if state.phase === 'problem' && state.failure}
					<InlineStatus icon="triangle-exclamation-point" tone="miss" status="camera-problem" text={t(PROBLEM[state.failure][0])} />
					{#if !(inAppBrowser() && NO_FIX.has(state.failure))}<p>{t(PROBLEM[state.failure][1])}</p>{/if}
				{:else}
					<InlineStatus quiet icon="shield-check" status="on-device" text={t('s18a.device')} />
				{/if}
			</div>
			<div class="go">
				<Button kind="go" icon={state.phase === 'idle' ? 'camera' : 'refresh-cw'} label={goLabel} off={state.phase === 'opening'} onclick={onAgain} />
				<Button kind="main" icon="arrow-right" label={w('sctest.next')} onclick={onNext} />
				<Button kind="second" icon="camera-off" label={w('sctest.off')} off={!state.cameraOn && state.phase !== 'opening'} onclick={onTurnOff} />
			</div>
		</section>

		<div class="tools">
			<section aria-labelledby="letters">
				<div class="head"><h2 id="letters">{w('sctest.letters')}</h2><InlineStatus quiet icon="list-checks" status="counts" text={w('sctest.counts')} /></div>
				<div class="letters">
					{#each state.signs as id (id)}
						<Button kind="second" label={letterOf(id)} sub={tally(id)} chosen={id === state.asked} onclick={() => pick(id)} />
					{/each}
				</div>
				{#if noCamera}<InlineStatus quiet icon="camera-off" status="no-camera-check" text={w('sctest.noCamera', { letters: noCamera })} />{/if}
			</section>

			<fieldset>
				<legend>{w('sctest.choice')}</legend>
				<div class="mark">
					<ChoiceRow label={w('sctest.choiceAsked')} name="intent" chosen={!state.wrong} off={busy} onchange={() => onWrong(false)} />
					<ChoiceRow label={w('sctest.choiceOther')} name="intent" chosen={state.wrong} off={busy} onchange={() => onWrong(true)} />
				</div>
				{#if state.wrong}
					<ol>
						<li>{w('sctest.step.asked', sign)}</li>
						<li><Select label={w('sctest.signed')} options={signedOptions} value={state.signed ?? ''} off={busy} onchange={(v: string) => onSigned(v || null)} /></li>
						<li>{w('sctest.step.go', { ...sign, button: goLabel })}</li>
					</ol>
				{/if}
			</fieldset>

			<section class="results">
				{#each wrongRows as r (`${r.asked}|${r.signed}`)}
					<p>{w('sctest.pair', { asked: letterOf(r.asked), signed: r.signed ? letterOf(r.signed) : '?', matched: r.matched, tries: r.tries })}</p>
				{/each}
				<div class="ends">
					<Button kind="second" icon="copy" label={w('sctest.copy')} onclick={onCopy} />
					<Button kind="warn" icon="trash" label={state.clearing ? w('sctest.clearSure') : t('s43.clear')} onclick={onClear} />
				</div>
				<div role="status">
					{#if state.copied}<InlineStatus icon={state.copied === 'yes' ? 'circle-check' : 'triangle-exclamation-point'} tone={state.copied === 'yes' ? 'right' : 'miss'} status="copied-{state.copied}" text={w(state.copied === 'yes' ? 'sctest.copied' : 'sctest.notCopied')} />{/if}
				</div>
			</section>
		</div>
	</div>
</AppFrame>

<style>
	p,
	h2 {
		margin: 0;
	}
	h2,
	legend,
	.name {
		padding: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	.page,
	.tools,
	.tools > :global(*),
	.stage {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		align-content: start;
		min-inline-size: 0;
	}
	.page {
		gap: var(--space-5);
		inline-size: 100%;
		max-inline-size: 40em;
	}
	.tools {
		gap: var(--space-4);
	}
	.tools > :global(*) {
		gap: var(--space-2);
	}
	/* A phone: the camera, then the photo beside the result, then the way on: one thumb, no scrolling between tries. */
	.stage {
		/* 30%: with the text at 200% the photo gives way to the words. */
		grid-template-columns: min(6rem, 30%) minmax(0, 1fr);
		grid-template-areas: 'camera camera' 'photo band' 'go go';
		gap: var(--space-3);
	}
	.camera {
		grid-area: camera;
	}
	.photo {
		grid-area: photo;
	}
	.photo :global(.signer-photo) {
		aspect-ratio: 8 / 9;
	}
	/* The result is the loudest thing on the page: it is read from an arm's length away. */
	.band {
		grid-area: band;
		display: grid;
		align-content: center;
		gap: var(--space-1);
		box-sizing: border-box;
		min-inline-size: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
	}
	.band:is(.good, .bad, .open) {
		border-color: var(--c-text);
	}
	.band.good {
		background: var(--c-right-fill);
	}
	.band.bad {
		background: var(--c-miss-fill);
	}
	.band:is(.good, .bad, .open) :global(.status) {
		color: var(--c-text);
		font-size: var(--text-lg);
	}
	.go {
		grid-area: go;
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(9rem, 100%), 1fr));
		gap: var(--space-2);
	}
	.go > :global(:last-child) {
		grid-column: 1 / -1;
	}
	.head {
		display: flex;
		flex-wrap: wrap;
		align-items: baseline;
		justify-content: space-between;
		gap: 0 var(--space-3);
	}
	.head :global(.status) {
		font-size: var(--text-sm);
	}
	.letters {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(var(--tap-min), 1fr));
		gap: var(--space-2);
	}
	/* A letter and its count fill the tile: no side padding, and no check mark, as an icon-only toggle: the fill and the
	   sunk edge say which letter is chosen. */
	.letters :global(.btn) {
		min-block-size: 3.5rem;
		padding: var(--space-1) 0;
		font-size: var(--text-xl);
	}
	.letters :global(.btn .icon) {
		display: none;
	}
	fieldset {
		margin: 0;
		padding: 0;
		border: 0;
	}
	legend {
		margin-block-end: var(--space-2);
	}
	ol {
		display: grid;
		gap: var(--space-1);
		margin: var(--space-2) 0 0;
		padding-inline-start: 1.5em;
	}
	/* Two buttons side by side on a phone: a little less side padding keeps "Try again" on one line. */
	:is(.go, .ends) :global(.btn) {
		padding-inline: var(--space-3);
	}
	.mark,
	.ends {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(10rem, 100%), 1fr));
		gap: var(--space-2);
	}
	/* One under the other on a phone: "Tangtangon ang mga ihap" does not fit half of it. */
	.ends {
		grid-template-columns: repeat(auto-fit, minmax(min(11rem, 100%), 1fr));
	}

	/* A laptop: the camera with the photo, the result and the buttons beside it, and the letters on the right. */
	@container app (min-width: 64em) {
		.page {
			grid-template-columns: minmax(0, 1fr) 29rem;
			max-inline-size: none;
		}
		/* Nine letters a row: all 26 fit in three rows, and the page needs no scrolling. */
		.letters {
			gap: var(--space-1);
		}
		.stage {
			grid-template-columns: minmax(0, 1fr) 15rem;
			grid-template-rows: auto auto 1fr;
			grid-template-areas: 'camera photo' 'camera band' 'camera go';
			gap: var(--space-3) var(--space-4);
		}
		.photo :global(.signer-photo) {
			aspect-ratio: 4 / 3;
		}
		.go {
			grid-template-columns: minmax(0, 1fr);
			align-content: start;
		}
	}
</style>
