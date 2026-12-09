<script lang="ts">
	// The live camera picture, handed into CameraFrame's `picture` snippet by a feature (S3-15d, FR-50). It does not
	// mirror: the frame's picture layer does, so the picture is mirrored once. With no stream (the stand-in checker)
	// it is a plain box in the frame's own colour. No text, so no text key.
	let { stream }: { stream: MediaStream | null } = $props();
	let video: HTMLVideoElement | undefined = $state();

	$effect(() => {
		if (video) video.srcObject = stream;
	});
</script>

{#if stream}
	<video bind:this={video} autoplay muted playsinline aria-hidden="true"></video>
{:else}
	<div class="blank" aria-hidden="true"></div>
{/if}

<style>
	video,
	.blank {
		display: block;
		inline-size: 100%;
		block-size: 100%;
	}
	video {
		object-fit: cover;
	}
	.blank {
		background: var(--c-text-2);
	}
</style>
