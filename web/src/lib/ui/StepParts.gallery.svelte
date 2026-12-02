<script lang="ts">
	// Gallery entry of StepParts: each part now in turn, so each shows done, now and to do.
	import StepParts from './StepParts.svelte';

	let { t }: { t: (key: string) => string } = $props();
	const parts = $derived([
		{ label: t('part.learn'), icon: 'book-open' },
		{ label: t('part.quiz'), icon: 'list-checks' },
		{ label: t('part.check'), icon: 'camera' }
	]);
</script>

<!-- Full-width cells: the bar takes the width a lesson screen gives it, so the laptop picture shows it at its real size. -->
<div class="frames">
	{#each [0, 1, 2] as now (now)}
		<div class="cell">
			<StepParts label={t('lesson.parts')} {parts} {now} done={t('mark.completed')} />
			<small>part {now + 1} now</small>
		</div>
	{/each}
</div>
