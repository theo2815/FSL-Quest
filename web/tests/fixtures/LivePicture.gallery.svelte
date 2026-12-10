<script lang="ts">
	// Test fixture (live-picture): SCR-19 Ready, SCR-20 Signing and SCR-22 Missed with the real camera on Chrome's fake
	// camera, for camera-picture.spec.ts. The stream comes in through each screen's state, as the app's camera run hands
	// in its checker's (camerarun.ts). It is never used by the app, and no frame is kept.
	import { onMount } from 'svelte';
	import { createCamera } from '#lib/signcheck/camera.ts';
	import SignCheckReadyScreen from '#lib/features/session/SignCheckReadyScreen.svelte';
	import { samples as ready } from '#lib/features/session/SignCheckReadyScreen.samples.ts';
	import SigningScreen from '#lib/features/session/SigningScreen.svelte';
	import { samples as signing } from '#lib/features/session/SigningScreen.samples.ts';
	import SignMissedScreen from '#lib/features/session/SignMissedScreen.svelte';
	import { samples as missed } from '#lib/features/session/SignMissedScreen.samples.ts';

	let stream: MediaStream | null = $state.raw(null);
	const none = () => {};

	onMount(() => {
		const camera = createCamera();
		// A page closed while the browser still asks ends the open with 'stopped': nothing to show then.
		camera.open().then((s) => (stream = s), none);
		return () => camera.stop();
	});
</script>

{#if stream}
	<SignCheckReadyScreen state={{ ...ready.list[0].state, stream }} onClose={none} onStart={none} onSkip={none} />
	<SigningScreen state={{ ...signing.list[0].state, stream }} onClose={none} onSkip={none} />
	<SignMissedScreen state={{ ...missed.list[0].state, stream }} onClose={none} onTryAgain={none} onSkip={none} />
{/if}
