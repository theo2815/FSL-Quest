<script lang="ts">
	// SCR-51 Check before you join (F-24; FR-79, FR-105, NFR-15, RA 10173): the class, the teacher, and who sees what,
	// before "Join". Cancel means not joined.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { JoinConfirmEvents, JoinConfirmState } from './JoinConfirmScreen.state.ts';

	let { state, onBack, onJoin, onCancel }: { state: JoinConfirmState } & JoinConfirmEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<TopBar title={t('btn.join')} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />{/snippet}
	<CardScreen>
		<h2>{t('s51.title')}</h2>
		<Facts
			items={[
				{ icon: 'users', head: t('s51.class.h'), text: state.className },
				{ icon: 'graduation-cap', head: t('s51.teacher.h'), text: state.teacher }
			]}
		/>
		<h3>{t('s51.see')}</h3>
		<Facts
			items={[
				{ icon: 'eye', head: t('s51.t.h'), text: t('s51.t') },
				{ icon: 'trophy', head: t('s51.c.h'), text: t('s51.c') },
				{ icon: 'log-out', text: t('s51.leave') }
			]}
		/>
		<Instruction icon="users" text={t('s51.ins')} />
		<ActionRow>
			<Button kind="go" icon="check" label={t('btn.joinnow')} onclick={onJoin} />
			<Button kind="quiet" label={t('btn.cancel')} onclick={onCancel} />
		</ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	h3 {
		margin: 0;
		font: var(--weight-strong) var(--text-lg) / var(--leading-tight) var(--font-body);
	}
</style>
