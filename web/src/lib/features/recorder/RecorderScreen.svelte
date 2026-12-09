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
	import { createRecorder, framesWithHand, LETTER_GROUPS, recordingFile, STUDY_ONLY, TAKES_PER_HAND, type Recording } from './recorder.ts';

	let { onClose }: { onClose: () => void } = $props();

	const seconds = numbers.signCheck.tryWindowSeconds;
	const WORDS = {
		title: 'Record hand points',
		notice: 'Your own hands only. Nothing is uploaded and no picture is saved: only hand points and one brightness number per frame.',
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
		startAt: 'Start at (seconds)',
		close: 'Close'
	};

	const content = loadContent('study');
	const letter = (id: string) => id.slice('sign-'.length).toUpperCase();

	let sign = $state('sign-a');
	let takes = $state<Record<string, number>>({});
	let saved = $state(0);
	let phase = $state<'idle' | 'running' | 'done' | 'failed'>('idle');
	let stream = $state.raw<MediaStream | null>(null);
	let last = $state.raw<HandFrame | null>(null);
	let recording = $state.raw<Recording | null>(null);
	// The chosen video stays in memory: it is never shown, copied or saved, only its hand points are (plan log 2026-12-10).
	let file = $state.raw<File | null>(null);
	let startAt = $state('0');
	let hand: ReturnType<typeof loadHand> | null = null;

	const take = $derived(takes[sign] ?? 1);
	const moving = $derived(LETTER_GROUPS.some((g) => g.signs.some((s) => s.id === sign && s.moving)));
	const startSecond = $derived(Math.max(0, Number(startAt) || 0));
	const takeLine = $derived(file ? WORDS.takeVideo(take, startSecond) : WORDS.take(take, take <= TAKES_PER_HAND ? 'right' : 'left'));
	const frameState = $derived(phase !== 'running' ? 'off' : last?.hands.length ? 'hands-seen' : 'no-hands');

	function openVideo() {
		const input = document.createElement('input');
		input.type = 'file';
		input.accept = 'video/*';
		input.onchange = () => (file = input.files?.[0] ?? null);
		input.click();
	}

	// A video that is never attached to the page: muted, at the start second, its frames handed on as a stream.
	async function videoStream(f: File, url: string, at: number): Promise<{ video: HTMLVideoElement; source: MediaStream }> {
		const video = document.createElement('video');
		video.muted = true;
		const event = (name: string) =>
			new Promise<void>((resolve, reject) => {
				video.addEventListener(name, () => resolve(), { once: true });
				video.addEventListener('error', () => reject(new Error(`video: ${f.type || 'unknown type'}`)), { once: true });
			});
		const loaded = event('loadedmetadata');
		video.src = url;
		await loaded;
		const seeked = event('seeked');
		video.currentTime = at;
		await seeked;
		await video.play();
		// captureStream is in Chrome but not yet in TypeScript's DOM types.
		return { video, source: (video as HTMLVideoElement & { captureStream(): MediaStream }).captureStream() };
	}

	async function startTake() {
		phase = 'running';
		last = null;
		recording = null;
		const recorder = createRecorder(sign, take, seconds * 1000, file ? 'internet-temp' : 'owner');
		let camera: Camera | null = null;
		let eyes: Eyes | null = null;
		let video: HTMLVideoElement | null = null;
		let url = '';
		try {
			const models = await (hand ??= loadHand());
			let source: MediaStream;
			if (file) {
				url = URL.createObjectURL(file);
				({ video, source } = await videoStream(file, url, startSecond));
			} else {
				camera = createCamera();
				source = stream = await camera.open();
			}
			const e = (eyes = createEyes(models));
			const ended = video;
			// shortcut: a camera taken away mid-take leaves the take waiting; reload the page. Fine for this owner-only tool.
			await new Promise<void>((resolve, reject) => {
				// A video that ends before the window is full finishes the take with the frames it gave.
				ended?.addEventListener('ended', () => resolve(), { once: true });
				e.onFrame((f) => {
					try {
						last = f;
						if (recorder.add(f)) resolve();
					} catch (error) {
						reject(error instanceof Error ? error : new Error(String(error)));
					}
				});
				e.start(source).catch(reject);
			});
			recording = recorder.finish();
			phase = 'done';
		} catch {
			hand = null;
			phase = 'failed';
		} finally {
			eyes?.stop();
			camera?.stop();
			video?.pause();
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
		URL.revokeObjectURL(url);
		takes[sign] = take + 1;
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
	<p>{WORDS.notice}</p>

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
	</div>
	{#if file}<Field label={WORDS.startAt} kind="number" min={0} bind:value={startAt} />{/if}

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
