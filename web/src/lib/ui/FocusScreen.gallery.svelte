<script lang="ts">
	// Gallery entry of FocusScreen, inside AppFrame with a long title: media and words (two columns at 1366 px), and
	// words only (one column at every width).
	import AppFrame from './AppFrame.svelte';
	import FocusScreen from './FocusScreen.svelte';
	import TopBar from './TopBar.svelte';
	import ProgressBar from './ProgressBar.svelte';
	import Instruction from './Instruction.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import ActionRow from './ActionRow.svelte';
	import Button from './Button.svelte';
	import Mascot from './Mascot.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

{#snippet words()}
	<h2>{t('s11.title')}</h2>
	<p>{t('s11.fsl')}</p>
	<Instruction icon="play" text={t('s11.ins')} />
	<ActionRow><Button kind="go" icon="play" label={t('btn.start')} /></ActionRow>
{/snippet}

<div class="frames">
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'close', label: t('lesson.close') }} />{/snippet}
				<FocusScreen>
					{#snippet head()}<ProgressBar value={2} max={5} text={t('s12b.count')} />{/snippet}
					{#snippet media()}
						<InlineStatus icon="timer" text={t('s11.time')} />
						<Mascot line={t('s12.bubble')} />
					{/snippet}
					{@render words()}
				</FocusScreen>
			</AppFrame>
		</div>
		<small>a count, media and words</small>
	</div>
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'close', label: t('lesson.close') }} />{/snippet}
				<FocusScreen>{@render words()}</FocusScreen>
			</AppFrame>
		</div>
		<small>words only</small>
	</div>
</div>

<style>
	h2 {
		margin: 0;
		font: 400 var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	p {
		margin: 0;
	}
</style>
