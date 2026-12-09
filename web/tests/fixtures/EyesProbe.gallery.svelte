<script lang="ts">
	// Test fixture (S3-15c): runs the eyes and the tracker worker on Chrome's fake camera for camera-worker.spec.ts. It
	// draws nothing and is never used by the app. It reads only the hand model, not loadModels(): there is no checker
	// file in shared/models/ until S3-17, and loadModels() refuses a build without one.
	import { onMount } from 'svelte';
	import models from 'virtual:fslq-models';
	import { createEyes, type Eyes, type HandFrame } from '#lib/signcheck/eyes.ts';

	onMount(() => {
		let eyes: Eyes | null = null;
		let stream: MediaStream | null = null;
		const frames: HandFrame[] = [];
		const probe = {
			frames,
			async start() {
				const hand = new Uint8Array(await (await fetch(models.hand)).arrayBuffer());
				stream = await navigator.mediaDevices.getUserMedia({ video: true });
				eyes = createEyes({ hand, wasmDir: models.wasmDir });
				eyes.onFrame((f) => frames.push(f));
				await eyes.start(stream);
			},
			stop() {
				eyes?.stop();
				stream?.getTracks().forEach((track) => track.stop());
			}
		};
		(window as unknown as { __eyesProbe: typeof probe }).__eyesProbe = probe;
	});
</script>
