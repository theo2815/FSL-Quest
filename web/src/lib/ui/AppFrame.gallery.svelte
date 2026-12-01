<script lang="ts">
	// Gallery entry of AppFrame: a main screen (tabs, a side panel, a chip) and a lesson screen (no tabs, close, the
	// lesson parts), each with a long title. Each frame takes its layout from its own width: bottom tabs at 360 px,
	// the rail and the side panel at 1366 px.
	import AppFrame from './AppFrame.svelte';
	import NavTabs from './NavTabs.svelte';
	import TopBar from './TopBar.svelte';
	import StepParts from './StepParts.svelte';
	import Instruction from './Instruction.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Mascot from './Mascot.svelte';

	let { t }: { t: (key: string) => string } = $props();
	const tabs = $derived([
		{ label: t('nav.home'), icon: 'house', current: true },
		{ label: t('nav.practice'), icon: 'rotate-ccw' },
		{ label: t('nav.progress'), icon: 'trophy' },
		{ label: t('nav.settings'), icon: 'settings' }
	]);
	const parts = $derived([
		{ label: t('part.learn'), icon: 'book-open' },
		{ label: t('part.quiz'), icon: 'list-checks' },
		{ label: t('part.check'), icon: 'camera' }
	]);
</script>

<div class="frames">
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} chips={[{ status: 'on-phone', text: t('chip.onphone') }]} />{/snippet}
				{#snippet nav()}<NavTabs label={t('nav.label')} {tabs} />{/snippet}
				{#snippet side()}<Mascot line={t('s09.bubble')} />{/snippet}
				<Instruction icon="map" text={t('s09.ins')} />
				<InlineStatus icon="info" text={t('s02.lead')} />
			</AppFrame>
		</div>
		<small>a main screen: tabs, a side panel, a chip</small>
	</div>
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}
					<TopBar title={t('s08.title')} exit={{ kind: 'close', label: t('lesson.close') }}>
						<StepParts label={t('lesson.parts')} {parts} now={0} done={t('mark.completed')} />
					</TopBar>
				{/snippet}
				<Instruction icon="play" text={t('s12.ins')} />
			</AppFrame>
		</div>
		<small>a lesson screen: no tabs, close</small>
	</div>
</div>
