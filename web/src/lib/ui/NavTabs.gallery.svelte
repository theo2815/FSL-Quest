<script lang="ts">
	// Gallery entry of NavTabs, inside AppFrame (the frame decides bottom tabs, rail or wide rail): this page, hover,
	// focus and pressed, standing still; then the rest state of every tab but the one this page.
	import AppFrame from './AppFrame.svelte';
	import NavTabs, { type Tab } from './NavTabs.svelte';
	import TopBar from './TopBar.svelte';
	import Instruction from './Instruction.svelte';

	let { t }: { t: (key: string) => string } = $props();
	const looks: Tab[] = $derived([
		{ label: t('nav.home'), icon: 'house', current: true },
		{ label: t('nav.practice'), icon: 'rotate-ccw', look: 'hover' },
		{ label: t('nav.progress'), icon: 'trophy', look: 'focus' },
		{ label: t('nav.settings'), icon: 'settings', look: 'pressed' }
	]);
	const rest: Tab[] = $derived([
		{ label: t('nav.home'), icon: 'house' },
		{ label: t('nav.practice'), icon: 'rotate-ccw' },
		{ label: t('nav.progress'), icon: 'trophy', current: true },
		{ label: t('nav.settings'), icon: 'settings' }
	]);
</script>

{#snippet frame(tabs: Tab[], name: string)}
	<div class="cell">
		<div class="shot phone">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} />{/snippet}
				{#snippet nav()}<NavTabs label={t('nav.label')} {tabs} />{/snippet}
				<Instruction icon="map" text={t('s09.ins')} />
			</AppFrame>
		</div>
		<small>{name}</small>
	</div>
{/snippet}

<div class="frames">
	{@render frame(looks, 'Home this page; Practice hover; Progress focus; Settings pressed')}
	{@render frame(rest, 'Progress this page; the others at rest')}
</div>

<style>
	/* A screen-high box that scrolls, as on a phone: the bottom tabs stick to its bottom edge. Without it the second
	   frame starts below the fold, and the sticky tabs sit at its top, over the page title. */
	.shot.phone {
		block-size: 36rem;
		overflow-y: auto;
	}
</style>
