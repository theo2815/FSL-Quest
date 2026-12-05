<script lang="ts">
	// SCR-90 Passed by teacher (F-46; FR-111, FR-112, FR-125): only after the teacher checked the sign in person, so
	// "Pass" stays off until "I checked this sign in person" is ticked. On a class lesson it counts as passed and toward
	// Mastered; on an assigned public lesson it counts for the class only, and the screen says so before the pass.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { courseName, itemMark } from './main.ts';
	import type { TeacherPassEvents, TeacherPassState } from './TeacherPassSheet.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: sheet, onPass, onCancel }: { state: TeacherPassState } & TeacherPassEvents = $props();

	// svelte-ignore state_referenced_locally
	let checked = $state(sheet.checked);

	const work = $derived(sheet.work.kind === 'lesson' ? sheet.work.title : t('s53.a1', { course: courseName(sheet.work.course), n: sheet.work.lesson }));
	const facts = $derived(
		sheet.work.kind === 'lesson'
			? [
					{ icon: 'circle-check', text: t('s90.counts') },
					{ icon: 'star', text: t('s90.mastery') }
				]
			: [
					{ icon: 'tree-palm', text: t('s90b.classonly') },
					{ icon: 'map', text: t('s90b.own') }
				]
	);
</script>

<Sheet open title={t('s90.title')} onclose={onCancel}>
	<p><strong>{sheet.student}</strong></p>
	<p>{t('s90.item', { work, sign: sheet.sign.word })}</p>
	<!-- Its result now, before what a pass does (audit L1105): the same mark as on the flags list (SCR-89). -->
	<InlineStatus {...itemMark(sheet.status)} />
	{#if sheet.offline}
		<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s90c.off')} />
		<Instruction icon="wifi-off" text={t('s90c.ins')} />
	{:else}
		<Facts items={[...facts, { icon: 'shield-check', text: t('s90.record') }]} />
		<ChoiceRow type="many" label={t('s90.check')} bind:chosen={checked} />
		<Instruction icon="circle-check" text={t('s90.ins')} />
	{/if}
	{#snippet actions()}
		<Button icon="circle-check" label={t('s90.pass')} off={sheet.offline || !checked} onclick={onPass} />
		<Button kind="second" label={t('btn.cancel')} autofocus onclick={onCancel} />
	{/snippet}
</Sheet>

<style>
	p {
		margin: 0;
		overflow-wrap: anywhere;
	}
</style>
