<script lang="ts">
	// SCR-14 Quick Quiz: Match (F-11; FR-28, FR-29, FR-128): signs on the left, meanings on the right, two columns at
	// every width. A right pair and a pair that is not one each show an icon and words at once.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import MatchBoard from '#lib/ui/MatchBoard.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { countKey } from './main.ts';
	import type { MatchEvents, MatchItem, MatchState } from './MatchScreen.state.ts';

	let { state, onClose, onPick, onNext }: { state: MatchState } & MatchEvents = $props();

	const MARKS = { right: 'mark.right', miss: 'mark.notpair' } as const;
	const item = (i: MatchItem) => ({
		text: i.label,
		state: i.mark,
		chosen: i.chosen,
		kind: i.photo ? ('photo' as const) : ('video' as const),
		photoSrc: i.photoSrc,
		mark: i.mark ? t(MARKS[i.mark]) : i.chosen ? t('mark.chosen') : undefined
	});
	// Every pair settled: the question is answered, so Next shows (audit L578).
	const settled = $derived([...state.signs, ...state.meanings].every((i) => i.mark));
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t(countKey(state.header, 's13.count'), state.count)} />
		{/snippet}
		<Instruction icon="list-checks" text={t('s14.ins')} />
		<MatchBoard signs={state.signs.map(item)} meanings={state.meanings.map(item)} onpick={onPick} />
		{#if settled}
			<Instruction icon="arrow-right" text={t('s13.ins.next')} />
			<ActionRow sticky><Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={onNext} /></ActionRow>
		{/if}
	</FocusScreen>
</AppFrame>
