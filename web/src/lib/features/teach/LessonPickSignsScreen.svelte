<script lang="ts">
	// SCR-78 Lesson builder, pick signs (F-39; FR-82): the app's own list only, searchable in the 3 languages, signs the
	// teacher has not unlocked too; 3 to 8 signs, and "Next" is off with its reason outside that. No upload control of
	// any kind, and a sign is its word only, no picture. No character in a builder.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import BuilderLayout from '#lib/ui/BuilderLayout.svelte';
	import Field from '#lib/ui/Field.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import EmptyState from '#lib/ui/EmptyState.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { courseName, pickRow, selectAll } from './main.ts';
	import type { LessonPickSignsEvents, LessonPickSignsState } from './LessonPickSignsScreen.state.ts';

	let { state, onBack, onSearch, onPick, onNext }: { state: LessonPickSignsState } & LessonPickSignsEvents = $props();

	const ids = $derived(state.picked.map((s) => s.id));

	const INS = {
		pick: { icon: 'search', key: 's78.ins' },
		few: { icon: 'circle-check', key: 's78b.ins' },
		full: { icon: 'arrow-right', key: 's78c.ins' }
	} as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('s73.newlesson')} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />
	{/snippet}
	<BuilderLayout trayTitle={t('s78.tray')}>
		<p class="step">{t('s78.step')}</p>
		{#if state.status !== 'none'}<Instruction icon={INS[state.status].icon} text={t(INS[state.status].key)} />{/if}
		<!-- Near the top, so the reason the other signs are off is in view where they are (audit L1047). -->
		{#if state.status === 'full'}<InlineStatus icon="info" status="full" text={t('s78c.full')} />{/if}
		<Field label={t('s78.search')} kind="search" value={state.search} hint={t('s78.hint')} autocomplete="off" oninput={onSearch} />
		<InlineStatus icon="info" text={t('s78.noupload')} />
		{#if state.status === 'none'}
			<EmptyState title={t('s78d.title')} icon="search" text={t('s78d.ins')} />
		{:else}
			{#each state.courses as { course, signs } (course)}
				{@const more = selectAll(signs, ids)}
				<Group title={courseName(course)} icon="tree-palm" fieldset>
					<!-- One onPick per sign (no new event, plan AF-17): the owner of this screen must add each pick to the
					     latest list, not to a copy taken before the first call, or only the last sign stays picked. -->
					<div class="all">
						<Button kind="quiet" icon="list-checks" label={t('s78.all')} off={!more.length} onclick={() => more.forEach((id) => onPick(id, true))} />
					</div>
					<div class="signs">
						{#each signs as sign (sign.id)}
							<ChoiceRow type="many" {...pickRow(sign, ids, state.status === 'full')} onchange={(chosen: boolean) => onPick(sign.id, chosen)} />
						{/each}
					</div>
				</Group>
			{/each}
		{/if}
		{#snippet tray()}
			{#if state.picked.length}
				<ol>
					{#each state.picked as sign (sign.id)}<li>{sign.word}</li>{/each}
				</ol>
			{/if}
		{/snippet}
		{#snippet bar()}
			<p class="count">{t('s78.count', { n: state.picked.length })}</p>
			{#if state.status === 'few'}
				<InlineStatus icon="triangle-exclamation-point" tone="miss" status="few" text={t('s78b.err')} />
			{/if}
			<Button icon="arrow-right" label={t('btn.next')} off={state.status === 'few'} onclick={onNext} />
		{/snippet}
	</BuilderLayout>
</AppFrame>

<style>
	.step,
	.count {
		margin: 0;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	/* Phone: one column. Laptop: 3 or 4 columns of signs (audit L1041), set by the frame's width, so 200% text gets fewer. */
	.signs {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 13em), 1fr));
		gap: var(--space-3);
	}
	.all {
		display: flex;
		justify-content: flex-start;
	}
	ol {
		display: grid;
		gap: var(--space-1);
		margin: 0;
		padding-inline-start: 1.5em;
		font-weight: var(--weight-strong);
	}
</style>
