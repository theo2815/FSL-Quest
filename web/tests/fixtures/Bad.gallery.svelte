<script lang="ts">
	// Self-test fixture (UB-05): one planted mistake per gallery check, so each check must fail on this entry.
	// Never used by the app; tests/gallery.spec.ts expects every check to find its mistake here.
	import Icon from '#lib/ui/Icon.svelte';
	import { t } from '#lib/data/text.svelte.ts';
</script>

<!-- skip: a camera step with no "Skip for now" -->
<section data-camera-step>
	<!-- no-character: the only instruction is inside the character -->
	<div data-mascot><p data-instruction><Icon name="camera" /><span>{t('s17b.ins')}</span></p></div>
	<!-- status: a status with no words -->
	<p data-status="offline"><Icon name="wifi-off" /></p>
	<!-- accessibility: grey text on sand -->
	<p class="grey">{t('s02.lead')}</p>
	<!-- targets: a 40 px button -->
	<button type="button" class="small">{t('btn.ok')}</button>
	<!-- motion: a loop that still moves under reduced motion -->
	<div class="loop" aria-hidden="true"></div>
	<!-- sound: an audio tag -->
	<audio></audio>
	<!-- overflow: a 2000 px box -->
	<div class="wide"></div>
</section>

<style>
	.grey {
		color: var(--p-locked);
		background: var(--p-sand);
	}
	.small {
		inline-size: 40px;
		block-size: 40px;
		padding: 0;
		overflow: visible;
		font: inherit;
	}
	.loop {
		inline-size: var(--space-6);
		block-size: var(--space-6);
		background: var(--c-primary);
		animation: turn 1s linear infinite;
	}
	.wide {
		inline-size: 2000px;
		block-size: var(--space-2);
	}
	@keyframes turn {
		to {
			rotate: 1turn;
		}
	}
</style>
