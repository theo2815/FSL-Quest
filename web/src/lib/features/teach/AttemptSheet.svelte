<script lang="ts">
	// SCR-88 One attempt, a sheet over the exam results (F-43; FR-100, FR-104, FR-111, NFR-42 to NFR-44): the device's
	// start and end times and the server's, "Received late" in words, and what to do with each camera item; or the
	// attempts from more than one device, each said counted, best or not counted, never by colour alone.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import ResultLine from '#lib/ui/ResultLine.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { Mark } from '#lib/ui/mark.ts';
	import { itemMark } from './main.ts';
	import type { AttemptEvents, AttemptState } from './AttemptSheet.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: sheet, onPass, onExcuse, onRedo, onDone }: { state: AttemptState } & AttemptEvents = $props();

	const COUNTED: Record<'counted' | 'best' | 'not-counted', Mark> = $derived({
		counted: { icon: 'check', status: 'counted', text: t('s88c.counted') },
		best: { icon: 'trophy', status: 'best', text: t('s88c.bestmark') },
		'not-counted': { icon: 'eye-off', status: 'not-counted', text: t('s88c.notcounted') }
	});
	const result = (r: { right: number; total: number }) => t('s57.res', { n: r.right, total: r.total });
</script>

<Sheet
	open
	title={sheet.kind === 'one'
		? t('s88b.title', { name: sheet.student, n: sheet.n, total: sheet.allowed })
		: t('s88c.title', { name: sheet.student, n: sheet.attempts.length })}
	onclose={onDone}
>
	{#if sheet.kind === 'one'}
		<ResultLine small text={result(sheet.result)} />
		<Facts
			items={[
				{ icon: 'smartphone', text: t('s88b.start', { date: sheet.started }) },
				{ icon: 'smartphone', text: t('s88b.end', { date: sheet.ended }) },
				{ icon: 'cloud-check', text: t('s88b.server', { date: sheet.received }) }
			]}
		/>
		{#if sheet.late}<InlineStatus icon="timer" status="late" text={t('s88b.latewhy')} />{/if}
		{#if sheet.items.length}
			<Instruction icon="camera-off" text={t('s88b.ins')} />
			<ul>
				{#each sheet.items as item, i (i)}
					<li>
						<!-- Quiet row buttons, each with its line under it; Excuse and Allow a redo only open their confirm (OS-2). -->
						<ListRow
							title={t('s58.i4', { n: item.n, sign: item.sign.word })}
							status={itemMark(item.status)}
							actions={item.status === 'skipped'
								? [
										{ label: t('s88b.excuse'), icon: 'eye-off', note: t('s88b.excuse.why'), onclick: () => onExcuse(i) },
										{ label: t('s88b.redo'), icon: 'refresh-cw', note: t('s88b.redo.why'), onclick: () => onRedo(i) }
									]
								: [{ label: t('s61.tpass'), icon: 'circle-check', kind: 'second', note: t('s89.pass.why'), onclick: () => onPass(i) }]}
						/>
					</li>
				{/each}
			</ul>
		{/if}
	{:else}
		<InlineStatus icon="info" status="extra" text={t('s88c.why', { n: sheet.attempts.length, phones: sheet.phones, allowed: sheet.allowed })} />
		<Instruction icon="info" text={t('s88c.ins')} />
		<ul>
			{#each sheet.attempts as attempt, i (i)}
				<li>
					<ListRow
						title={t('s88c.at1', { n: i + 1, device: attempt.device, date: attempt.started, result: result(attempt.result) })}
						status={COUNTED[attempt.counted]}
					/>
				</li>
			{/each}
		</ul>
	{/if}
	{#snippet actions()}
		<Button label={t('btn.done')} autofocus onclick={onDone} />
	{/snippet}
</Sheet>

<style>
	ul {
		display: grid;
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
	}
</style>
