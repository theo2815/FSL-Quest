<script lang="ts">
	// SCR-57 Exam handed in (F-28; FR-97, FR-98, FR-99, FR-102, FR-104, FR-110): the result at once, as items right,
	// never a percent; how many camera items were skipped; when the answers open. Each missed or skipped camera item is
	// named with its own flag, while the review stays locked (FR-102). Offline it is saved and sent later. No character.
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
	import ListRow from '#lib/ui/ListRow.svelte';
	import { examRow } from './main.ts';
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
			<p>{t('s57b.item')}</p>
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
		{#if state.flag?.length}
			<ul>
				{#each state.flag as item (item.n)}
					{@const row = examRow(item)}
					<li>
						<ListRow
							flat
							title={row.title}
							status={row.mark}
							actions={[{ icon: 'flag', label: t('s57.flag'), onclick: () => onFlag(item.n) }]}
						/>
					</li>
				{/each}
			</ul>
		{/if}
		<Instruction icon="arrow-left" text={t(!state.sent ? 's57b.ins' : state.flag?.length ? 's57.ins' : 's55d.ins')} />
		<ActionRow><Button kind="go" icon="arrow-left" label={t('s57.back')} onclick={onBack} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2,
	p,
	ul {
		margin: 0;
	}
	ul {
		display: grid;
		padding: 0;
		list-style: none;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
