<script lang="ts">
	// SCR-72 Create a class (F-35; FR-70, FR-125, NFR-33): one name, then "Create"; the class gets its own code. Offline
	// the typed name stays and "Create" is off, with the reason in words.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Field from '#lib/ui/Field.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { CreateClassEvents, CreateClassState } from './CreateClassScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onCreate }: { state: CreateClassState } & CreateClassEvents = $props();

	// svelte-ignore state_referenced_locally
	let name = $state(screen.name);

	const offline = $derived(screen.status === 'offline');
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t('btn.create')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={offline ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<CardScreen>
		<h2>{t('s72.title')}</h2>
		<!-- 60 characters, as the mockup draws it; no requirement names a longest name (plan § Fields for AR-2). The name
		     kind is one line that wraps a long name and never takes a line break (AF-10). -->
		<Field
			label={t('s72.label')}
			kind="name"
			bind:value={name}
			maxlength={60}
			hint={screen.status === 'type' ? t('s72.hint') : undefined}
			error={screen.status === 'empty' ? t('s72b.err') : undefined}
			left={screen.status === 'empty'}
		/>
		<!-- No "Type a name, then tap Create" line: the label, the hint and the error say it (AF-40, audit L1003). The code
		     line is the instruction, so one stays in view with the character hidden (NFR-23). -->
		{#if offline}
			<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s72c.off')} />
			<Instruction icon="wifi-off" text={t('s72c.ins')} />
		{:else}
			<Instruction icon="key-round" text={t('s72.code')} />
		{/if}
		<ActionRow><Button icon="plus" label={t('btn.createnow')} off={offline} onclick={() => onCreate(name)} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
