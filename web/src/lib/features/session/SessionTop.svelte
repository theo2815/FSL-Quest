<script lang="ts">
	// The top bar of every lesson screen: close, the lesson's name, the offline chip, and the three lesson parts.
	import { t } from '#lib/data/text.svelte.ts';
	import TopBar from '#lib/ui/TopBar.svelte';
	import StepParts from '#lib/ui/StepParts.svelte';
	import type { Header } from './main.ts';

	let { header, onClose }: { header: Header; onClose: () => void } = $props();
</script>

{#snippet parts()}
	<StepParts
		label={t('lesson.parts')}
		parts={[
			{ label: t('part.learn'), icon: 'book-open' },
			{ label: t('part.quiz'), icon: 'list-checks' },
			{ label: t('part.check'), icon: 'camera' }
		]}
		now={header.part ?? 0}
		done={t('mark.completed')}
	/>
{/snippet}

<TopBar
	title={t(header.title)}
	exit={{ kind: 'close', label: t('lesson.close'), onclick: onClose }}
	chips={[
		...(header.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
		...(header.cameraOff ? [{ status: 'camera-off' as const, text: t('cam.off') }] : [])
	]}
	children={header.part === undefined ? undefined : parts}
/>
