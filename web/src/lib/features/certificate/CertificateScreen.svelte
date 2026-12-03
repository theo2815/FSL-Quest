<script lang="ts">
	// SCR-32 Certificate of Completion (F-18; FR-06, FR-60 to FR-62): its four parts, the name, the date, what the card
	// covered and the line that it marks completion, not FSL proficiency. It never says "proficient", "fluent" or
	// "certified". The character stands beside it, never on it. It keeps its landscape shape and only grows taller when
	// its words need the room (a phone, big text). The burst celebrates it (still under reduced motion). Saving it as a
	// file (SCR-34) is Later.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import RewardBurst from '#lib/ui/RewardBurst.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CertificateEvents, CertificateState } from './CertificateScreen.state.ts';

	let { state, onClose, onContinue }: { state: CertificateState } & CertificateEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t(state.title)} exit={{ kind: 'close', label: t('fq.close'), onclick: onClose }} />
	{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot use="quest-passed" line={t('s32.bubble')} />{/snippet}
		<RewardBurst icon="graduation-cap" word={t('s32.word')} />
		<article aria-labelledby="cert-title">
			<p class="brand">{t('brand')}</p>
			<h2 id="cert-title">{t('cert.title')}</h2>
			<p>{t('cert.given')}</p>
			<p class="name">{state.name}</p>
			<p>{t('cert.for')} <b>{t(state.card)}</b></p>
			<p>{t(state.covered)}</p>
			<p><span class="label">{t('cert.datelabel')}</span> {state.date}</p>
			<!-- The rule's line, as big and as dark as the date (OS-13). -->
			<p>{t('cert.line')}</p>
		</article>
		<Instruction icon="house" text={t('s32.ins')} />
		<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.continue')} onclick={onContinue} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	/* The paper: a double rule inside the card, the words centred. */
	article {
		display: grid;
		align-content: center;
		gap: var(--space-2);
		aspect-ratio: 1.414 / 1;
		padding: var(--space-4);
		border: 0.375rem double var(--c-primary);
		border-radius: var(--radius-md);
		background: var(--c-bg);
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	p,
	h2 {
		margin: 0;
	}
	.brand {
		color: var(--c-primary);
		font-weight: var(--weight-strong);
		letter-spacing: 0.15em;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	.name {
		justify-self: center;
		padding-inline: var(--space-4);
		border-block-end: 0.125rem solid var(--c-locked-edge);
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
	.label {
		color: var(--c-text-2);
	}
</style>
