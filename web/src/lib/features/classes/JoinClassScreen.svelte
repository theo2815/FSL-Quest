<script lang="ts">
	// SCR-50 Join a class (F-24; FR-72, FR-75, FR-78, FR-125, NFR-21): one code field, not six boxes, so pasting and
	// the keyboard's autofill work. A guest is asked to sign up first; offline and after 10 wrong codes the field is off.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Field from '#lib/ui/Field.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { JoinClassEvents, JoinClassState } from './JoinClassScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onNext, onSignUp, onNotNow, onHome }: { state: JoinClassState } & JoinClassEvents = $props();

	// svelte-ignore state_referenced_locally
	let code = $state(screen.code);

	const INS = {
		type: ['key-round', 's50.ins'],
		wrong: ['pencil', 's50b.ins'],
		wait: ['timer', 's50c.ins'],
		offline: ['wifi-off', 's50e.ins']
	} as const;
	const chips = $derived(
		screen.status === 'guest'
			? [{ status: 'on-phone' as const, text: t('chip.onphone') }]
			: screen.status === 'offline'
				? [{ status: 'offline' as const, text: t('chip.offline') }]
				: []
	);
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('btn.join')} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} {chips} />
	{/snippet}
	<CardScreen>
		{#if screen.status === 'guest'}
			<h2>{t('s50d.title')}</h2>
			<Facts
				items={[
					{ icon: 'users', text: t('s50d.why') },
					{ icon: 'star', text: t('s50d.keep') }
				]}
			/>
			<Instruction icon="log-in" text={t('s50d.ins')} />
			<ActionRow>
				<Button kind="go" icon="log-in" label={t('btn.signup')} onclick={onSignUp} />
				<Button kind="quiet" label={t('btn.notnow')} onclick={onNotNow} />
			</ActionRow>
		{:else}
			{@const ins = INS[screen.status]}
			<h2>{t('s50.title')}</h2>
			{#if screen.status === 'type'}<p>{t('s50.from')}</p>{/if}
			{#if screen.status === 'wait'}<ErrorState icon="timer" title={t('s50c.title')} text={t('s50c.msg')} />{/if}
			{#if screen.status === 'offline'}<InlineStatus icon="wifi-off" status="needs-internet" text={t('s39e.need')} />{/if}
			<Field
				label={t('s50.label')}
				kind="code"
				bind:value={code}
				hint={screen.status === 'type' ? t('s50.hint') : undefined}
				error={screen.status === 'wrong' ? t('s50b.err') : undefined}
				left={screen.status === 'wrong'}
				off={screen.status === 'wait' ? t('s50c.title') : screen.status === 'offline' ? t('s50e.msg') : undefined}
			/>
			<Instruction icon={ins[0]} text={t(ins[1])} />
			{#if screen.status === 'type' || screen.status === 'wrong'}
				<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={() => onNext(code)} /></ActionRow>
			{:else if screen.status === 'wait'}
				<ActionRow><Button kind="second" icon="house" label={t('btn.tohome')} onclick={onHome} /></ActionRow>
			{/if}
		{/if}
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	p {
		margin: 0;
	}
</style>
