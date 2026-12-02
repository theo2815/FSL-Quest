<script lang="ts">
	// SCR-26 Challenge start (F-15; FR-34, FR-35, FR-128): what the Challenge holds, said before it starts: the items, a
	// harder mix, signs in a row each checked on its own, 3 tries, "Skip for now" on every camera item, and what makes
	// it Mastered.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { ChallengeStartEvents, ChallengeStartState } from './ChallengeStartScreen.state.ts';

	let { state, onClose, onStart }: { state: ChallengeStartState } & ChallengeStartEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot use="quest-ready" line={t('s26.bubble')} />{/snippet}
		<h2>{t('s26.title')}</h2>
		<Facts
			items={[
				{ icon: 'list-checks', text: t('s26.items', { n: state.items }) },
				{ icon: 'flame', text: t('s26.mix') },
				{ icon: 'camera', text: t('s26.row') },
				{ icon: 'refresh-cw', text: t('s26.tries') },
				{ icon: 'skip-forward', text: t('s26.skip') },
				{ icon: 'star', text: t('s26.mastered') }
			]}
		/>
		<Instruction icon="play" text={t('s26.ins')} />
		<ActionRow><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
</style>
