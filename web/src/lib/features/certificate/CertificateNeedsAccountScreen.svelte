<script lang="ts">
	// SCR-33 Certificate needs an account (F-18; FR-07, FR-63, FR-125): a guest who passed is told the certificate needs
	// an account, that signing up needs no redo, and that the pass is saved on this phone. Offline, the screen says
	// sign-up needs the internet and its button is off; "Not now" always works.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CertificateNeedsAccountEvents, CertificateNeedsAccountState } from './CertificateNeedsAccountScreen.state.ts';

	let { state, onClose, onSignUp, onNotNow }: { state: CertificateNeedsAccountState } & CertificateNeedsAccountEvents =
		$props();

	const saved = $derived({ icon: 'smartphone', text: t('s33.saved') });
	const noRedo = $derived({ icon: 'award', text: t('s33.noredo') });
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t(state.title)}
			exit={{ kind: 'close', label: t('fq.close'), onclick: onClose }}
			chips={[
				state.offline
					? { status: 'offline' as const, text: t('chip.offline') }
					: { status: 'on-phone' as const, text: t('chip.onphone') }
			]}
		/>
	{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot pose={state.offline ? 'offline' : 'proud'} line={t('s33.bubble')} />{/snippet}
		<h2>{t('s33.title')}</h2>
		{#if !onSignUp}
			<!-- No sign-up event: no line asks for an account, online or not (s2-19-fix, OS-4). -->
			<Facts items={[{ icon: 'user', text: t('s33.need') }, saved]} />
			<Instruction icon="house" text={t('s33.ins.nosignup')} />
		{:else if state.offline}
			<InlineStatus icon="wifi-off" tone="offline" status="offline" text={t('s33b.offline')} />
			<Facts items={[saved, noRedo]} />
			<Instruction icon="wifi-off" text={t('s33b.ins')} />
		{:else}
			<Facts items={[{ icon: 'user', text: t('s33.need') }, noRedo, saved]} />
			<Instruction icon="log-in" text={t('s33.ins')} />
		{/if}
		<ActionRow>
			{#if onSignUp}
				<Button kind="go" icon="log-in" label={t('btn.signup')} off={state.offline} onclick={onSignUp} />
				<Button kind="second" label={t('btn.notnow')} onclick={onNotNow} />
			{:else}
				<Button kind="go" label={t('btn.notnow')} onclick={onNotNow} />
			{/if}
		</ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-3xl) / var(--leading-tight) var(--font-display);
	}
</style>
