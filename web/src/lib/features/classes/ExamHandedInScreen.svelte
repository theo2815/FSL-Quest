<script lang="ts">
	// SCR-57 Exam handed in (F-28; FR-97, FR-98, FR-99, FR-102, FR-104, FR-110): the result at once, as items right,
	// never a percent; how many camera items were skipped; when the answers open. Offline it is saved and sent later.
	// No character.
	import { oneLine, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import ResultLine from '#lib/ui/ResultLine.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { ExamHandedInEvents, ExamHandedInState } from './ExamHandedInScreen.state.ts';

	let { state, onBack, onFlag }: { state: ExamHandedInState } & ExamHandedInEvents = $props();
	const review = $derived({ icon: 'lock', text: t('s57.review', { date: oneLine(state.reviewOpens) }) });
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={state.title}
			chips={[
				...(state.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
				...(state.sent ? [] : [{ status: 'waiting' as const, text: t('chip.waiting') }])
			]}
		/>
	{/snippet}
	<CardScreen>
		{#if state.timeUp}
			<h2>{t('s57b.title')}</h2>
			<p>{t('s57b.msg')}</p>
		{:else}
			<h2>{t('s57.title')}</h2>
			<p>{t('s57.kind')}</p>
		{/if}
		<ResultLine text={t('s57.res', state.result)} />
		{#if state.sent}
			<Facts
				items={[
					...(state.skipped ? [{ icon: 'skip-forward', text: t('s57.skipped', { n: state.skipped }) }] : []),
					...(state.attempt ? [{ icon: 'refresh-cw', text: t('s55.att', state.attempt) }] : []),
					review
				]}
			/>
			<InlineStatus icon="cloud-check" status="sent" text={t('s57.sent')} />
		{:else}
			<InlineStatus icon="refresh-cw" status="waiting" text={t('s57b.wait')} />
			<Facts items={[review]} />
		{/if}
		<Instruction icon="arrow-left" text={t(state.flaggable ? 's57.ins' : state.sent ? 's55d.ins' : 's57b.ins')} />
		<ActionRow>
			<Button kind="go" icon="arrow-left" label={t('s57.back')} onclick={onBack} />
			{#if state.flaggable}<Button kind="second" icon="flag" label={t('s57.flag')} onclick={onFlag} />{/if}
		</ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
