<script lang="ts">
	// Test fixture (LH-9, NFR-07): the real checker with a live feed open and the skeleton mounted, on Chrome's fake
	// camera, for camera-fps.spec.ts. The fake camera shows no hand, so the skeleton draws nothing. It is never used by the
	// app; the count is a number only (framesHanded), and no frame or point is kept, logged or sent (FR-42).
	import { onMount } from 'svelte';
	import CameraFrame from '#lib/ui/CameraFrame.svelte';
	import { framesHanded } from '#lib/signcheck/eyes.ts';
	import { createWebChecker, LiveHandSkeleton, type LiveFeed } from '#lib/signcheck/index.ts';
	import Preview from '#lib/signcheck/Preview.svelte';

	const checker = createWebChecker();
	let stream: MediaStream | null = $state.raw(null);
	let feed: LiveFeed | null = $state.raw(null);

	onMount(() => {
		const probe = {
			async start() {
				await checker.start();
				stream = checker.stream;
				feed = checker.openLive();
			},
			handed: framesHanded
		};
		(window as unknown as { __liveProbe: typeof probe }).__liveProbe = probe;
		return () => checker.stop();
	});
</script>

<CameraFrame state="ready" text="Hold your hands where the camera can see them." camera="Camera on">
	{#snippet picture()}<Preview {stream} /><LiveHandSkeleton {feed} />{/snippet}
</CameraFrame>
