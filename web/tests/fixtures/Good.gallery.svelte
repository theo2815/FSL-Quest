<script lang="ts">
	// Self-test fixture (UB-05): every gallery check must pass on this entry. Never used by the app.
	// It holds what the Bad fixture gets wrong, done right. Raw elements are fine here: tests/ is not the app.
	import Icon from '#lib/ui/Icon.svelte';
	import { t } from '#lib/data/text.svelte.ts';
</script>

<section data-camera-step>
	<p data-instruction><Icon name="skip-forward" /><span>{t('s17b.ins')}</span></p>
	<div data-mascot>Bao</div>
	<p data-status="offline"><Icon name="wifi-off" /><span>{t('chip.offline')}</span></p>
	<p class="words">{t('s02.lead')}</p>
	<div class="loop" aria-hidden="true"></div>
	<button type="button" data-skip>{t('btn.skip')}</button>
</section>

<style>
	section {
		display: grid;
		gap: var(--space-3);
		max-inline-size: var(--measure);
	}
	p {
		display: flex;
		gap: var(--space-2);
		margin: 0;
	}
	.words {
		color: var(--c-text);
		background: var(--c-bg);
	}
	button {
		min-block-size: var(--tap-min);
		min-inline-size: var(--tap-min);
		font: inherit;
	}
	.loop {
		inline-size: var(--space-6);
		block-size: var(--space-6);
		background: var(--c-primary);
	}
	@media (prefers-reduced-motion: no-preference) {
		.loop {
			animation: turn 1s linear infinite;
		}
	}
	@keyframes turn {
		to {
			rotate: 1turn;
		}
	}
</style>
