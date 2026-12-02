<script lang="ts">
	// Gallery entry of NextStep: a label, the lesson's name and the game button.
	import NextStep from './NextStep.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<NextStep label={t('s09.next')} name={t('s09.next.name')} action={t('btn.start')} />
		<small>start</small>
	</div>
	<div class="cell">
		<NextStep label={t('s09.next')} name={t('s53.a1', { course: t('course.everyday'), n: 3 })} action={t('btn.continue')} icon="arrow-right" />
		<small>continue</small>
	</div>
</div>
