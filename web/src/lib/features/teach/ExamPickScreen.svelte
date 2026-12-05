<script lang="ts">
	// SCR-82 Exam builder, signs and question types (F-42; FR-47, FR-91): signs from the app's own list, no upload;
	// Watch & Pick, Match and Sign Check, with Sign Check only for signs on the camera list. A sign off the list says so,
	// and Sign Check is never hidden without its reason. No sign picked: "Next" is off and says why. No character.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import BuilderLayout from '#lib/ui/BuilderLayout.svelte';
	import Field from '#lib/ui/Field.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { cameraCount, courseName, EXAM_TYPES, examRow, signCheckOff, typeName } from './main.ts';
	import type { ExamPickEvents, ExamPickState } from './ExamPickScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onPick, onType, onNext }: { state: ExamPickState } & ExamPickEvents = $props();

	// svelte-ignore state_referenced_locally
	let name = $state(screen.name);

	const none = $derived(screen.picked.length === 0);
	const signs = $derived(screen.courses.flatMap((c) => c.signs));
	const scOff = $derived(signCheckOff(signs, screen.picked));
	const ins = $derived(
		none ? (['search', 's82b.ins'] as const) : scOff ? (['list-checks', 's82c.ins'] as const) : (['search', 's82.ins'] as const)
	);
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('s73.newexam')} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} />
	{/snippet}
	<BuilderLayout trayTitle={t('s78.tray')}>
		<p class="step">{t('s82.step')}</p>
		<Instruction icon={ins[0]} text={t(ins[1])} />
		<!-- 60 characters, as the mockup draws it; no requirement names a longest name (plan § Fields for AR-2). A name
		     field, as the lesson name: one line that grows rather than cut the name off at 320 px and 200% text. -->
		<Field label={t('s82.name')} kind="name" bind:value={name} maxlength={60} autocomplete="off" />
		<InlineStatus icon="info" text={t('s78.noupload')} />
		{#each screen.courses as { course, signs } (course)}
			<Group title={courseName(course)} icon="tree-palm" fieldset>
				<div class="signs">
					{#each signs as sign (sign.id)}
						<ChoiceRow type="many" {...examRow(sign, screen.picked)} onchange={(chosen: boolean) => onPick(sign.id, chosen)} />
					{/each}
				</div>
			</Group>
		{/each}
		<Group title={t('s82.types')} icon="list-checks" hint={t('s82.typeshint')} fieldset>
			{#each EXAM_TYPES as type (type)}
				{@const off = type === 'sign-check' && scOff}
				<ChoiceRow
					type="many"
					label={typeName(type)}
					chosen={!off && screen.types.includes(type)}
					{off}
					sub={type !== 'sign-check'
						? undefined
						: off
							? { icon: 'camera-off', status: 'no-camera', text: t('s82c.off') }
							: { icon: 'camera', text: t('s82.schint') }}
					onchange={(chosen: boolean) => onType(type, chosen)}
				/>
			{/each}
		</Group>
		{#snippet tray()}
			{#if !none}
				<ol>
					{#each screen.picked as id (id)}{@const sign = signs.find((s) => s.id === id)}{#if sign}<li>{sign.word}</li>{/if}{/each}
				</ol>
				<!-- How many camera items the exam will have, from the picks (FR-47; audit L1074). -->
				<InlineStatus icon="camera" text={cameraCount(signs, screen.picked, screen.types)} />
			{/if}
		{/snippet}
		<!-- The count and Next stay in view on a phone while the long list scrolls (audit L1071), as on SCR-78. -->
		{#snippet bar()}
			<p class="count">{t('s82.count', { n: screen.picked.length })}</p>
			{#if none}<InlineStatus icon="triangle-exclamation-point" tone="miss" status="none" text={t('s82b.err')} />{/if}
			<Button icon="arrow-right" label={t('btn.next')} off={none} onclick={() => onNext(name)} />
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
	/* Phone: one column. Laptop: 3 or 4 columns of signs (audit L1071), set by the frame's width, so 200% text gets fewer. */
	.signs {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 13em), 1fr));
		gap: var(--space-3);
	}
	ol {
		display: grid;
		gap: var(--space-1);
		margin: 0;
		padding-inline-start: 1.5em;
		font-weight: var(--weight-strong);
	}
</style>
