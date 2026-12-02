<script lang="ts">
	// SCR-07 Sign-up reminder (F-06; FR-10, FR-63): shown to a guest at 3 moments, each once; closes with one tap.
	// Its host screen opens it; "Not now" is the safe choice and has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { SignUpReminderEvents, SignUpReminderState } from './SignUpReminderSheet.state.ts';

	let { state, onSignUp, onNotNow }: { state: SignUpReminderState } & SignUpReminderEvents = $props();

	const TITLES = { lesson: 's07.a.title', topic: 's07.b.title', final: 's07.c.title' } as const;
	// Each moment has its own Bao line, so the third reminder does not read as the first again (AF-25).
	const BUBBLES = { lesson: 's07.bubble', topic: 's07.b.bubble', final: 's07.c.bubble' } as const;
</script>

<Sheet open title={t(TITLES[state.moment])} onclose={onNotNow}>
	<Mascot pose="rest" line={t(BUBBLES[state.moment])} />
	<Instruction icon="cloud-check" text={t('s07.ins')} />
	<!-- Before a Final Quest the reason is the certificate, which needs an account (FR-63). -->
	<p>{t(state.moment === 'final' ? 's07.c.why' : 's07.why')}</p>
	{#snippet actions()}
		<Button icon="log-in" label={t('btn.signup')} onclick={onSignUp} />
		<Button kind="second" label={t('btn.notnow')} autofocus onclick={onNotNow} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
	}
</style>
