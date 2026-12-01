<script lang="ts">
	// Gallery entry of PathStop: the 5 marks of FR-24; your next stop; locked, saying what opens it; needs internet
	// once; hover, focus, pressed.
	import PathStop from './PathStop.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
</script>

<div class="states">
	<div class="cell">
		<PathStop status="not-started" word={t('mark.notstarted')} name={t('s10.l1')} next={t('mark.next')} />
		<small>not started, your next stop</small>
	</div>
	<div class="cell">
		<PathStop status="locked" word={t('mark.locked')} name={t('s10.l2')} opens={t('s10.opens.l1')} />
		<small>locked: says what opens it</small>
	</div>
	<div class="cell"><PathStop status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} /><small>in progress</small></div>
	<div class="cell"><PathStop status="completed" word={t('mark.completed')} name={t('s10.l1')} /><small>completed</small></div>
	<div class="cell"><PathStop status="mastered" word={t('mark.mastered')} name={t('s10.l1')} /><small>mastered</small></div>
	<div class="cell">
		<PathStop status="not-started" word={t('mark.notstarted')} name={t('s10.challenge')} needsInternet={t('s10.need')} />
		<small>needs internet once</small>
	</div>
	{#each looks as look (look)}
		<div class="cell"><PathStop status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} {look} /><small>{look}</small></div>
	{/each}
</div>
