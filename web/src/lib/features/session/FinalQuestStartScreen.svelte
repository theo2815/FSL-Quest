<script lang="ts">
	// SCR-29 Final Quest start (F-16; FR-31, FR-36 to FR-38, FR-44, FR-63, FR-128): the items, the pass mark as a count
	// ("16 of 20"), and before the quest starts that a skipped camera item counts as not passed. A guest is told now that
	// the certificate needs an account; "Start" stays the main button, so a guest is never pushed to sign up. With no
	// camera step (FR-48) it draws no skip or tries fact.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { FinalQuestStartEvents, FinalQuestStartState } from './FinalQuestStartScreen.state.ts';

	let { state, onClose, onStart, onSignUp }: { state: FinalQuestStartState } & FinalQuestStartEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot use="quest-ready" line={t('s29.bubble')} />{/snippet}
		<h2>{t('s29.title')}</h2>
		<InlineStatus icon="trophy" text={t('s29.card', { card: t(state.card) })} />
		<Facts
			items={[
				{ icon: 'list-checks', text: t('s29.items', { n: state.items }) },
				{ icon: 'flag', text: t('s29.pass', { n: state.pass, total: state.items }) },
				...(state.header.noCamera
					? []
					: [
							{ icon: 'skip-forward', text: t('s29.skip') },
							{ icon: 'refresh-cw', text: t('s29.tries') }
						]),
				...(state.guest
					? []
					: [
							{ icon: 'star', text: t('s29.retry') },
							{ icon: 'award', text: t('s29.cert') }
						])
			]}
		/>
		{#if state.guest && onSignUp}
			<Note text={t('s29b.guest')} />
			<Instruction icon="play" text={t('s29b.ins')} />
		{:else if state.guest}
			<!-- With no sign-up event, no line asks the guest to sign up (s2-19-fix, OS-4). -->
			<Note text={t('s29b.guest.nosignup')} />
			<Instruction icon="play" text={t('s26.ins')} />
		{:else}
			<Instruction icon="play" text={t('s26.ins')} />
		{/if}
		<ActionRow><Button kind="go" icon="play" label={t('btn.start')} onclick={onStart} /></ActionRow>
		<!-- Its own row: beside Start, "Sign up with Google" broke into two lines at a laptop's card width. -->
		{#if state.guest && onSignUp}<ActionRow><Button kind="second" icon="log-in" label={t('btn.signup')} onclick={onSignUp} /></ActionRow>{/if}
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
</style>
