<script lang="ts">
	// SCR-04 Check your name (F-04, F-07; FR-06): the name from Google, confirmed before the first certificate or class
	// join. An empty first name shows its error after the user leaves the field, or taps Save (the Field rule).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Field from '#lib/ui/Field.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CheckNameEvents, CheckNameState } from './CheckNameScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onSave }: { state: CheckNameState } & CheckNameEvents = $props();

	// The typed name starts from the state; the screen keeps what the user types until Save hands it out.
	// svelte-ignore state_referenced_locally
	let first = $state(screen.first);
	// svelte-ignore state_referenced_locally
	let last = $state(screen.last);
	let tried = $state(false);
	const empty = $derived(!first.trim());

	function save() {
		tried = true;
		if (!empty) onSave({ first: first.trim(), last: last.trim() });
	}
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('s04.title')} chips={screen.backedUp ? [{ status: 'backed-up', text: t('chip.backedup') }] : []} />
	{/snippet}
	<CardScreen>
		<Instruction icon="pencil" text={t('s04.ins')} />
		<p>{t('s04.why')}</p>
		<Field
			label={t('s04.first')}
			bind:value={first}
			autocomplete="given-name"
			wide
			error={empty ? t('s04.err') : undefined}
			left={screen.left || tried}
		/>
		<Field label={t('s04.last')} bind:value={last} autocomplete="family-name" wide />
		{#if screen.backedUp}<InlineStatus icon="cloud-check" text={t('s04.moved')} />{/if}
		<!-- No ActionRow: its 24rem cap is for wide pages; in this narrow card the fields and the button fill it (AF-25). -->
		<Button kind="go" icon="check" label={t('s04.save')} onclick={save} />
	</CardScreen>
</AppFrame>

<style>
	p {
		margin: 0;
	}
</style>
