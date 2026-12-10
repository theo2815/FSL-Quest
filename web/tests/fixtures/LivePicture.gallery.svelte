<script lang="ts">
	// Test fixture (live-picture): SCR-20 Signing with the real camera on Chrome's fake camera, for camera-picture.spec.ts.
	// The stream comes in through the screen's state, as the app's camera run hands in its checker's (camerarun.ts).
	// It is never used by the app, and no frame is kept.
	import { onMount } from 'svelte';
	import { createCamera } from '#lib/signcheck/camera.ts';
	import SigningScreen from '#lib/features/session/SigningScreen.svelte';
	import { samples } from '#lib/features/session/SigningScreen.samples.ts';

	let stream: MediaStream | null = $state.raw(null);

	onMount(() => {
		const camera = createCamera();
		void camera.open().then((s) => (stream = s));
		return () => camera.stop();
	});
</script>

{#if stream}
	<SigningScreen state={{ ...samples.list[0].state, stream }} onClose={() => {}} onSkip={() => {}} />
{/if}
