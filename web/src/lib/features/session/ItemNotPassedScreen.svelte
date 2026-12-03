<script lang="ts">
	// SCR-30 "On to the next item" (F-16; FR-44, FR-52): in a Final Quest (and an exam, SCR-56) all 3 tries of a camera
	// item are used, so the item is not passed and the run moves on; no demo replay. The camera is off, so this is not a
	// camera step. The miss is about the sign, in the warm miss colour with an icon and words, and gives the sign's tip
	// once the FSL reviewer has written it. In an exam there is no tip and no character: it says the camera can be
	// flagged after handing in (FR-101, FR-110). A result, not a camera step: no "Camera off" chip (audit L898).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Note from '#lib/ui/Note.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { countKey, withBao } from './main.ts';
	import type { ItemNotPassedEvents, ItemNotPassedState } from './ItemNotPassedScreen.state.ts';

	let { state, onClose, onNext }: { state: ItemNotPassedState } & ItemNotPassedEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={{ ...state.header, cameraOff: false }} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar
				value={state.count.n}
				max={state.count.total}
				text={t(countKey(state.header, 's12a.count'), state.count)}
			/>
		{/snippet}
		<h2>{t('s30b.title')}</h2>
		<InlineStatus icon="x" tone="miss" status="not-passed" text={t('s30b.status', { n: state.count.n })} />
		{#if state.header.run === 'exam'}
			<p>{t('s56c.msg')}</p>
			<Note text={t('s56c.flag')} />
		{:else}
			<p>{t('s30b.msg', { sign: t(state.sign) })}</p>
			{#if state.tip}<Note kind="mistake" head={t('s22.tip')} text={t(state.tip)} />{/if}
		{/if}
		{#if withBao(state.header)}<Mascot pose="almost" line={t('s30b.bubble')} />{/if}
		<Instruction icon="arrow-right" text={t('s30b.ins')} />
		<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={onNext} /></ActionRow>
	</FocusScreen>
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
