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

	const INS = { type: 's72.ins', empty: 's72b.ins', offline: 's72c.ins' } as const;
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
		<!-- 60 characters, as the mockup draws it; no requirement names a longest name (plan § Fields for AR-2). The long
		     kind wraps: a one-line field hid most of a 60-character name at 320 px and 200% text (UB-52 overflow check). -->
		<Field
			label={t('s72.label')}
			kind="long"
			bind:value={name}
			maxlength={60}
			hint={screen.status === 'type' ? t('s72.hint') : undefined}
			error={screen.status === 'empty' ? t('s72b.err') : undefined}
			left={screen.status === 'empty'}
		/>
		{#if screen.status === 'type'}<InlineStatus icon="key-round" text={t('s72.code')} />{/if}
		{#if offline}<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s72c.off')} />{/if}
		<Instruction icon={offline ? 'wifi-off' : 'pencil'} text={t(INS[screen.status])} />
		<ActionRow><Button icon="plus" label={t('btn.createnow')} off={offline} onclick={() => onCreate(name)} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
