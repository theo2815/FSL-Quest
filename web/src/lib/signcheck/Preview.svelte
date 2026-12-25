<script module lang="ts">
	// The video of a running camera while no screen shows it: the next screen takes the same one, so the picture does not go
	// blank between two screens (camera-blink). In memory only; it lets go of the picture when the camera ends (FR-42, FR-54).
	const spare = new WeakMap<MediaStream, HTMLVideoElement>();

	function videoOf(stream: MediaStream): HTMLVideoElement {
		const kept = spare.get(stream);
		spare.delete(stream);
		if (kept) return kept;
		const video = document.createElement('video');
		video.muted = true;
		video.playsInline = true;
		video.srcObject = stream;
		// The browser pauses a video that leaves the page. Kept playing, it never holds or shows an old picture.
		const play = () => void (stream.active && video.play().catch(() => {}));
		video.onpause = play;
		play();
		for (const track of stream.getTracks()) track.addEventListener('ended', () => (video.srcObject = null), { once: true });
		return video;
	}
</script>

<script lang="ts">
	// The live camera picture, handed into CameraFrame's `picture` snippet by a feature (S3-15d, FR-50). It does not
	// mirror: the frame's picture layer does, so the picture is mirrored once. With no stream (the stand-in checker)
	// it is a plain box in the frame's own colour. No text, so no text key.
	let { stream }: { stream: MediaStream | null } = $props();
	// The same stream handed in again must not be set again: the browser would load it anew, and the picture would blink.
	const live = $derived(stream);

	const show = (from: MediaStream) => (box: HTMLElement) => {
		const video = videoOf(from);
		box.append(video);
		return () => {
			video.remove();
			spare.set(from, video);
		};
	};
</script>

{#if live}
	<div class="box" aria-hidden="true" {@attach show(live)}></div>
{:else}
	<div class="box blank" aria-hidden="true"></div>
{/if}

<style>
	.box,
	.box > :global(video) {
		display: block;
		inline-size: 100%;
		block-size: 100%;
	}
	.box > :global(video) {
		object-fit: cover;
	}
	.blank {
		background: var(--c-text-2);
	}
</style>
