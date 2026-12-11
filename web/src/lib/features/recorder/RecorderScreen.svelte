<script lang="ts">
	// The recorder of hand points (S3-16, FR-42, FR-49, F-282, F-430): a tool for the owner in a study build only, so its
	// words are English and live here, not in the text files. One take at a time; a take keeps hand points and one
	// brightness number per frame, never a picture. The page has no fetch, no upload and no storage (the lint wall).
	import { loadContent } from '#lib/data/content.ts';
	import { numbers } from '#lib/data/rules.ts';
	import { createCamera, type Camera } from '#lib/signcheck/camera.ts';
	import { createEyes, type Eyes, type HandFrame } from '#lib/signcheck/eyes.ts';
	import { loadHand } from '#lib/signcheck/load.ts';
	import Preview from '#lib/signcheck/Preview.svelte';
	import Button from '#lib/ui/Button.svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import Field from '#lib/ui/Field.svelte';
	import SignerBox from '#lib/ui/SignerBox.svelte';
	import {
		CAMERA_CLAIMS,
		createRecorder,
		framesWithHand,
		LETTER_GROUPS,
		recordingFile,
		STUDY_ONLY,
		TAKES_PER_HAND,
		TAKE_GRACE_MS,
		takeClaim,
		VIDEO_CLAIMS,
		type Recording
	} from './recorder.ts';

	let { onClose }: { onClose: () => void } = $props();

	const seconds = numbers.signCheck.tryWindowSeconds;
	const WORDS = {
		title: 'Record hand points',
		notice: 'Nothing is uploaded and no picture is saved: only hand points and one brightness number per frame.',
		// Whose hands a take holds (RG-2, F-443): the researcher picks it, and it goes into the file.
		whose: 'Whose hands',
		claim: {
			owner: 'My own hands',
			volunteer: 'Consented volunteer',
			'internet-temp': 'Internet video (temporary)',
			'os2c-drive': 'Drive video (OS-2c)',
			'os2c-kaggle': 'Kaggle set (OS-2c)'
		} satisfies Record<Recording['hands'], string>,
		claimNotice: {
			owner: 'Your own hands only.',
			volunteer:
				'Only a volunteer who signed the consent, once OS-2b clears volunteers. Move their files into a folder named by signer code, never by name, before the next volunteer starts.',
			'internet-temp': 'Its points stay on this laptop and never build a checker.',
			'os2c-drive': 'Only the Drive video cleared by OS-2c. It is never shown or saved.',
			'os2c-kaggle': 'Only the Kaggle set cleared by OS-2c.'
		} satisfies Record<Recording['hands'], string>,
		nextVolunteer: 'Next volunteer',
		lesson: (n: number, from: string, to: string) => `Lesson ${n} (${from}–${to})`,
		trace: `Trace the letter within ${seconds} seconds`,
		hold: 'Hold the letter in view',
		start: 'Start take',
		take: (n: number, hand: string) => `Take ${n}: show the letter with your ${hand} hand`,
		takeVideo: (n: number, s: number) => `Take ${n}: video from ${s} s`,
		cameraOn: 'Camera on',
		cameraOff: 'Camera off',
		withHand: (a: number, b: number) => `Frames with a hand: ${a} of ${b}`,
		save: 'Save file',
		discard: 'Discard',
		saved: (n: number) => `Saved this session: ${n}`,
		failed: 'The camera or the model did not start. Nothing was saved.',
		openVideo: 'Open video file',
		useCamera: 'Use the camera',
		startAt: 'Start at (seconds)',
		close: 'Close'
	};

	const content = loadContent('study');
	const letter = (id: string) => id.slice('sign-'.length).toUpperCase();

	let sign = $state('sign-a');
	// The next take of each claim and sign: a volunteer's first take is take 1, as the owner's is.
	let takes = $state<Record<string, number>>({});
	let saved = $state(0);
	let phase = $state<'idle' | 'running' | 'done' | 'failed'>('idle');
	let stream = $state.raw<MediaStream | null>(null);
	let last = $state.raw<HandFrame | null>(null);
	let recording = $state.raw<Recording | null>(null);
	// The chosen video stays in memory: it is never shown, copied or saved, only its hand points are (plan log 2026-12-10).
	let file = $state.raw<File | null>(null);
	let startAt = $state('0');
	let picked = $state<Recording['hands'] | null>(null);
	let hand: ReturnType<typeof loadHand> | null = null;

	const claims = $derived(file ? VIDEO_CLAIMS : CAMERA_CLAIMS);
	const claim = $derived(takeClaim(file !== null, picked));
	const take = $derived(takes[`${claim}:${sign}`] ?? 1);
	const moving = $derived(LETTER_GROUPS.some((g) => g.signs.some((s) => s.id === sign && s.moving)));
	const startSecond = $derived(Math.max(0, Number(startAt) || 0));
	const takeLine = $derived(file ? WORDS.takeVideo(take, startSecond) : WORDS.take(take, take <= TAKES_PER_HAND ? 'right' : 'left'));
	const frameState = $derived(phase !== 'running' ? 'off' : last?.hands.length ? 'hands-seen' : 'no-hands');

	function openVideo() {
		const input = document.createElement('input');
		input.type = 'file';
		input.accept = 'video/*';
		input.onchange = () => {
			file = input.files?.[0] ?? null;
			// A new input starts at its own first claim: a pick never carries from the camera to a video or back.
			picked = null;
		};
		input.click();
	}

	// One event of the video, or its error; both listeners go once it settles.
	function videoEvent(video: HTMLVideoElement, name: string): Promise<void> {
		const listening = new AbortController();
		return new Promise<void>((resolve, reject) => {
			video.addEventListener(name, () => resolve(), { signal: listening.signal });
			video.addEventListener('error', () => reject(new Error('video')), { signal: listening.signal });
		}).finally(() => listening.abort());
	}

	// Ends the take that is running (the page closes mid-take): the camera and the eyes stop at once.
	let cancel: (() => void) | null = null;
	$effect(() => () => cancel?.());

	async function startTake() {
		phase = 'running';
		last = null;
		recording = null;
		const chosen = file;
		const recorder = createRecorder(sign, take, seconds * 1000, claim);
		const taking = new AbortController();
		cancel = () => taking.abort();
		let camera: Camera | null = null;
		let eyes: Eyes | null = null;
		let video: HTMLVideoElement | null = null;
		let url = '';
		let timer = 0;
		taking.signal.addEventListener('abort', () => {
			eyes?.stop();
			camera?.stop();
		});
		try {
			const models = await (hand ??= loadHand());
			taking.signal.throwIfAborted();
			let source: MediaStream;
			if (chosen) {
				// A video that is never attached to the page: muted, its frames handed on as a stream.
				url = URL.createObjectURL(chosen);
				const v = (video = document.createElement('video'));
				v.muted = true;
				const loaded = videoEvent(v, 'loadedmetadata');
				v.src = url;
				await loaded;
				await v.play();
				// captureStream is in Chrome but not yet in TypeScript's DOM types.
				source = (v as HTMLVideoElement & { captureStream(): MediaStream }).captureStream();
			} else {
				camera = createCamera();
				source = stream = await camera.open();
			}
			taking.signal.throwIfAborted();
			const e = (eyes = createEyes(models));
			await e.start(source);
			// The eyes took seconds to load while the video played: the take starts at the start second only now.
			if (video) {
				const seeked = videoEvent(video, 'seeked');
				video.currentTime = startSecond;
				await seeked;
				await video.play();
			}
			taking.signal.throwIfAborted();
			const ended = video;
			await new Promise<void>((resolve, reject) => {
				taking.signal.addEventListener('abort', () => reject(new Error('closed')));
				timer = window.setTimeout(resolve, seconds * 1000 + TAKE_GRACE_MS);
				// A video that ends before the window is full finishes the take with the frames it gave.
				if (ended?.ended) resolve();
				ended?.addEventListener('ended', () => resolve());
				e.onFrame((f) => {
					try {
						last = f;
						if (recorder.add(f)) resolve();
					} catch (error) {
						reject(error instanceof Error ? error : new Error(String(error)));
					}
				});
			});
			recording = recorder.finish();
			phase = 'done';
		} catch {
			hand = null;
			// A video that failed is dropped, so the next take can use the camera, as the owner's.
			if (chosen) {
				file = null;
				picked = null;
			}
			phase = 'failed';
		} finally {
			clearTimeout(timer);
			cancel = null;
			eyes?.stop();
			camera?.stop();
			if (video) {
				video.pause();
				video.removeAttribute('src');
				video.load();
			}
			if (url) URL.revokeObjectURL(url);
			stream = null;
		}
	}

	function save() {
		if (!recording) return;
		const { name, text } = recordingFile(recording);
		const url = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
		const link = document.createElement('a');
		link.href = url;
		link.download = name;
		link.click();
		// Later, not at once: some browsers read the file after click() returns.
		setTimeout(() => URL.revokeObjectURL(url));
		// The take of the recording, not of the letter chosen since.
		takes[`${recording.hands}:${recording.sign}`] = recording.take + 1;
		saved += 1;
		discard();
	}

	function discard() {
		recording = null;
		last = null;
		phase = 'idle';
	}
</script>

<main class="recorder" data-study={STUDY_ONLY}>
	<h1>{WORDS.title}</h1>
	<p>{WORDS.claimNotice[claim]} {WORDS.notice}</p>

	{#each LETTER_GROUPS as group (group.lesson)}
		<section class="group">
			<h2>{WORDS.lesson(group.lesson, letter(group.signs[0].id), letter(group.signs[group.signs.length - 1].id))}</h2>
			<div class="letters">
				{#each group.signs as s (s.id)}
					<Button label={letter(s.id)} kind="second" chosen={s.id === sign} off={phase === 'running'} onclick={() => (sign = s.id)} />
				{/each}
			</div>
		</section>
	{/each}

	<div class="take">
		<div class="photo">
			<SignerBox kind="photo" text={content.signs.get(sign)?.meaning.en ?? letter(sign)} photoSrc={content.signs.get(sign)?.media?.photo} />
		</div>
		<div class="camera">
			<CameraFrame state={frameState} text={moving ? WORDS.trace : WORDS.hold} camera={stream ? WORDS.cameraOn : WORDS.cameraOff}>
				{#snippet picture()}<Preview {stream} />{/snippet}
			</CameraFrame>
		</div>
	</div>

	<p>{takeLine}</p>
	<div class="row">
		<Button label={WORDS.openVideo} kind="second" off={phase === 'running'} onclick={openVideo} />
		{#if file}<Button label={WORDS.useCamera} kind="second" off={phase === 'running'} onclick={() => ((file = null), (picked = null))} />{/if}
	</div>
	{#if file}<Field label={WORDS.startAt} kind="number" min={0} bind:value={startAt} />{/if}
	<p>{WORDS.whose}</p>
	<div class="row">
		{#each claims as c (c)}
			<Button label={WORDS.claim[c]} kind="second" chosen={c === claim} off={phase !== 'idle' && phase !== 'failed'} onclick={() => (picked = c)} />
		{/each}
		<!-- Each volunteer's takes start at take 1, right hand first. -->
		{#if claim === 'volunteer'}<Button
				label={WORDS.nextVolunteer}
				kind="second"
				off={phase !== 'idle' && phase !== 'failed'}
				onclick={() => (takes = Object.fromEntries(Object.entries(takes).filter(([k]) => !k.startsWith('volunteer:'))))}
			/>{/if}
	</div>

	{#if phase === 'done' && recording}
		<p>{WORDS.withHand(framesWithHand(recording), recording.frames.length)}</p>
		<div class="row">
			<Button label={WORDS.save} onclick={save} />
			<Button label={WORDS.discard} kind="second" onclick={discard} />
		</div>
	{:else}
		{#if phase === 'failed'}<p>{WORDS.failed}</p>{/if}
		<Button label={WORDS.start} loading={phase === 'running' ? WORDS.start : undefined} onclick={startTake} />
	{/if}

	<p>{WORDS.saved(saved)}</p>
	<Button label={WORDS.close} kind="quiet" onclick={onClose} />
</main>

<style>
	.recorder {
		display: grid;
		gap: var(--space-3);
		max-inline-size: 60rem;
		margin-inline: auto;
		padding: var(--space-4);
	}
	h1,
	h2,
	p {
		margin: 0;
	}
	.group {
		display: grid;
		gap: var(--space-2);
	}
	.letters,
	.row {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2);
	}
	.take {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
		gap: var(--space-3);
	}
</style>
