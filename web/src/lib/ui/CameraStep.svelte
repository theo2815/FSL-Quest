<script lang="ts">
	// Every camera step is one CameraStep (design-system.md § Part B): what it holds, then "Skip for now" under it,
	// never on the camera view and never behind the character (FR-45, NFR-28). A screen cannot forget the skip.
	import type { ComponentProps, Snippet } from 'svelte';
	import SkipForNow from './SkipForNow.svelte';

	let { children, ...skip }: ComponentProps<typeof SkipForNow> & { children: Snippet } = $props();
</script>

<section class="step" data-camera-step>
	{@render children()}
	<SkipForNow {...skip} />
</section>

<style>
	.step {
		display: grid;
		gap: var(--space-4);
		inline-size: 100%;
		min-inline-size: 0;
	}
</style>
