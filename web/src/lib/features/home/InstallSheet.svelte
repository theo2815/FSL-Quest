<script lang="ts">
	// SCR-42 Install the website, website only (F-23; FR-121, NFR-33): "Add to home screen", and whether the lessons are
	// ready offline. A stopped download says so in plain words, with a way forward. Its host screen opens it.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { InstallEvents, InstallState } from './InstallSheet.state.ts';

	let { state, onAdd, onContinue, onTryAgain, onNotNow }: { state: InstallState } & InstallEvents = $props();
</script>

<Sheet open title={t(state.status === 'ready' ? 's42b.title' : 's42.title')} onclose={onNotNow}>
	{#if state.status === 'downloading'}
		<Mascot pose="wait" line={t('s42.bubble')} />
		<!-- With no Add button, the line points to the browser's own menu (s2-19-fix-2, OS-4). -->
		{#if onAdd}<Instruction icon="download" text={t('s42.ins')} />{:else}<Instruction icon="menu" text={t('s42.ins.noadd')} />{/if}
		<!-- role=status keeps the count announced as it moves, as the old Loading line did. -->
		<div role="status">
			<ProgressBar value={state.done} max={state.total} text={t('s42.loading', { done: state.done, total: state.total })} />
		</div>
	{:else if state.status === 'ready'}
		<Mascot pose="look" line={t('s42b.bubble')} />
		<Instruction icon="circle-check" text={t('s42b.ins')} />
		<InlineStatus icon="circle-check" tone="right" status="ready" text={t('s42b.state', { total: state.total })} />
	{:else}
		<Instruction icon="refresh-cw" text={t('s42c.ins')} />
		<ErrorState title={t('s42c.title')} text={t('s42c.more')} />
	{/if}
	{#snippet actions()}
		{#if state.status === 'downloading'}
			{#if onAdd}<Button icon="download" label={t('s42.add')} onclick={onAdd} />{/if}
			<Button kind="quiet" label={t('btn.notnow')} autofocus onclick={onNotNow} />
		{:else if state.status === 'ready'}
			<Button kind="go" icon="play" label={t('btn.continue')} autofocus onclick={onContinue} />
		{:else}
			<Button icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
			<Button kind="quiet" label={t('btn.notnow')} autofocus onclick={onNotNow} />
		{/if}
	{/snippet}
</Sheet>
