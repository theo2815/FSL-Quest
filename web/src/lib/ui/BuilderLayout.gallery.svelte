<script lang="ts">
	// Gallery entry of BuilderLayout, inside AppFrame with a long title: a long list, the tray and the bar (the bar
	// sticks to the bottom of the phone screen while the list scrolls; at 1366 px tray and bar sit beside the list).
	// The sign names are sample values.
	import AppFrame from './AppFrame.svelte';
	import BuilderLayout from './BuilderLayout.svelte';
	import TopBar from './TopBar.svelte';
	import Instruction from './Instruction.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Note from './Note.svelte';
	import Group from './Group.svelte';
	import ChoiceRow from './ChoiceRow.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
	const signs = 'ABCDEFGHIJKL'.split('');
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
					<Group title={t('course.alphabet')} icon="tree-palm" fieldset>
						{#each signs as sign, i (sign)}<ChoiceRow type="many" label={sign} chosen={i < 2} />{/each}
					</Group>
					{#snippet tray()}
						<ol>
							<li>A</li>
							<li>B</li>
						</ol>
					{/snippet}
					{#snippet bar()}
						<p class="count">{t('s78.count2')}</p>
						<Button icon="arrow-right" label={t('btn.next')} />
					{/snippet}
				</BuilderLayout>
			</AppFrame>
		</div>
		<small>a long list, the tray and the sticky bar, 2 picked</small>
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
