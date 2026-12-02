<script lang="ts">
	// The top bar of every lesson screen: close, the lesson's name, the offline, backup and camera-off chips, and the
	// three lesson parts. A Challenge, a Final Quest or a practice set names its own close button; practice has its mark.
	import { t } from '#lib/data/text.svelte.ts';
	import TopBar from '#lib/ui/TopBar.svelte';
	import StepParts from '#lib/ui/StepParts.svelte';
	import type { Header } from './main.ts';

	let { header, onClose }: { header: Header; onClose: () => void } = $props();

	const CLOSE = { lesson: 'lesson.close', challenge: 'ch.close', final: 'fq.close', practice: 's37.close' } as const;
	const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup' } as const;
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
	exit={{ kind: 'close', label: t(CLOSE[header.run ?? 'lesson']), onclick: onClose }}
	chips={[
		...(header.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
		...(header.run === 'practice' ? [{ status: 'practice' as const, text: t('s37.mark') }] : []),
		...(header.backup ? [{ status: header.backup, text: t(BACKUP[header.backup]) }] : []),
		...(header.cameraOff ? [{ status: 'camera-off' as const, text: t('cam.off') }] : [])
	]}
	children={header.part === undefined ? undefined : parts}
/>
