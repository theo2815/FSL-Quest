<script lang="ts">
	// Test fixture (S3-15c, S3-15d): runs the camera, the eyes and the tracker worker on Chrome's fake camera for
	// camera-worker.spec.ts and camera-eyes.spec.ts, and draws the picture in the camera frame. It is never used by the
	// app. It reads only the hand model, not loadModels(): there is no checker file in shared/models/ until S3-17, and
	// loadModels() refuses a build without one.
	import { onMount } from 'svelte';
	import models from 'virtual:fslq-models';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import { createCamera } from '#lib/signcheck/camera.ts';
	import { createEyes, type Eyes, type HandFrame } from '#lib/signcheck/eyes.ts';
	import Preview from '#lib/signcheck/Preview.svelte';

	const camera = createCamera();
	let stream: MediaStream | null = $state(null);

	onMount(() => {
		let eyes: Eyes | null = null;
		const frames: HandFrame[] = [];
		const stopCamera = () => {
			camera.stop();
			stream = null;
		};
		const probe = {
			frames,
			async start() {
				const hand = new Uint8Array(await (await fetch(models.hand)).arrayBuffer());
				stream = await camera.open();
				eyes = createEyes({ hand, wasmDir: models.wasmDir });
				eyes.onFrame((f) => frames.push(f));
				await eyes.start(stream);
			},
			/** The camera alone, with no worker: for the timing tests of camera-eyes.spec.ts. */
			async open() {
				stream = await camera.open();
			},
			stop() {
				eyes?.stop();
				stopCamera();
			},
			stopCamera,
			trackState(): 'live' | 'ended' | 'none' {
				return camera.stream?.getVideoTracks()[0]?.readyState ?? 'none';
			}
		};
		(window as unknown as { __eyesProbe: typeof probe }).__eyesProbe = probe;
	});
</script>

<CameraFrame state="ready" text="Hold your hands where the camera can see them." camera="Camera on">
	{#snippet picture()}<Preview {stream} />{/snippet}
</CameraFrame>
