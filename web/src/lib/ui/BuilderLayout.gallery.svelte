<script lang="ts">
	// Gallery entry of BuilderLayout, inside AppFrame with a long title: the list and the tray (under the list at
	// 360 px, beside it at 1366 px). The picked sign names are sample values.
	import AppFrame from './AppFrame.svelte';
	import BuilderLayout from './BuilderLayout.svelte';
	import TopBar from './TopBar.svelte';
	import Instruction from './Instruction.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Note from './Note.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="frames">
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'back', label: t('btn.back') }} />{/snippet}
				<BuilderLayout trayTitle={t('s78.tray')}>
					<Instruction icon="search" text={t('s78.ins')} />
					<Note text={t('s78.noupload')} />
					<InlineStatus icon="lock" text={t('s78.locked')} />
					{#snippet tray()}
						<p class="count">{t('s78.count2')}</p>
						<ol>
							<li>A</li>
							<li>B</li>
						</ol>
					{/snippet}
				</BuilderLayout>
			</AppFrame>
		</div>
		<small>the list and the tray, 2 picked</small>
	</div>
</div>

<style>
	.count {
		margin: 0;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	ol {
		display: grid;
		gap: var(--space-1);
		margin: 0;
		padding-inline-start: 1.5em;
		font-weight: var(--weight-strong);
	}
</style>
