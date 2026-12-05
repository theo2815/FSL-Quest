<script lang="ts">
	// The top bar of every lesson screen: close, the lesson's name, the offline, backup and camera-off chips, and the
	// lesson parts (two when the lesson has no camera step). A Challenge, a Final Quest or a practice set names its own close button; practice has its mark.
	// An exam has no close button and shows its countdown, as words and a bar, always in view (FR-98). Its way out is one
	// steady "Hand in now" under the bar on every item, which opens the confirm (SCR-56h, OS-21); in the last minute a
	// line there says the time hands the answers in (OS-22).
	import { t } from '#lib/data/text.svelte.ts';
	import TopBar from '#lib/ui/TopBar.svelte';
	import StepParts from '#lib/ui/StepParts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Button from '#lib/ui/Button.svelte';
	import { countdown, headerTitle, lessonParts, type Header } from './main.ts';

	/** `onClose` closes a lesson; in an exam it is "Hand in now", which opens the confirm. */
	let { header, onClose }: { header: Header; onClose: () => void } = $props();

	const CLOSE = { lesson: 'lesson.close', challenge: 'ch.close', final: 'fq.close', practice: 's37.close', redo: 'lesson.close' } as const;
	const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup' } as const;
	const PARTS = {
		learn: { label: 'part.learn', icon: 'book-open' },
		quiz: { label: 'part.quiz', icon: 'list-checks' },
		check: { label: 'part.check', icon: 'camera' }
	} as const;
	const run = $derived(header.run ?? 'lesson');
	const timer = $derived(header.timer && countdown(header.timer.left));
</script>

{#snippet handIn()}
	{#if timer?.status === 'last-minute'}<InlineStatus icon="timer" text={t('s56.lastline')} />{/if}
	<Button kind="quiet" icon="check" label={t('s56g.handin')} onclick={onClose} />
{/snippet}

{#snippet parts()}
	<StepParts
		label={t('lesson.parts')}
		parts={lessonParts(header).map((part) => ({ label: t(PARTS[part].label), icon: PARTS[part].icon }))}
		now={header.part ?? 0}
		done={t('mark.completed')}
	/>
{/snippet}

<TopBar
	title={headerTitle(header)}
	exit={run === 'exam' ? undefined : { kind: 'close', label: t(CLOSE[run]), onclick: onClose }}
	chips={[
		...(timer ? [timer] : []),
		...(header.run === 'practice' ? [{ status: 'practice' as const, text: t('s37.mark') }] : []),
		// TopBar shows the first two chips: Camera off is about this step, so offline or backup never pushes it out.
		...(header.cameraOff ? [{ status: 'camera-off' as const, text: t('cam.off') }] : []),
		...(header.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
		...(header.backup ? [{ status: header.backup, text: t(BACKUP[header.backup]) }] : [])
	]}
	time={header.timer && { value: header.timer.left, max: header.timer.limit, label: t('s56.timebar') }}
	children={run === 'exam' ? handIn : header.part === undefined ? undefined : parts}
/>
