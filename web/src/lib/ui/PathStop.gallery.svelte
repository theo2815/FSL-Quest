<script lang="ts">
	// Gallery entry of PathStop: the 5 marks of FR-24 on FSL Alphabet's islands; your next stop with its flag; locked,
	// saying what opens it; the Challenge with "needs internet once"; the Final Quest; hover, focus, pressed.
	import PathStop from './PathStop.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
	const course = 'fsl-alphabet';
</script>

<div class="states">
	<div class="cell">
		<PathStop status="not-started" word={t('mark.notstarted')} name={t('s10.l1')} {course} step={1} next={t('mark.next')} />
		<small>not started, your next stop</small>
	</div>
	<div class="cell">
		<PathStop status="locked" word={t('mark.locked')} name={t('s10.l2')} {course} step={2} opens={t('s10.opens.l1')} />
		<small>locked: says what opens it</small>
	</div>
	<div class="cell">
		<PathStop status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} {course} step={2} />
		<small>in progress</small>
	</div>
	<div class="cell"><PathStop status="completed" word={t('mark.completed')} name={t('s10.l1')} {course} step={1} /><small>completed</small></div>
	<div class="cell"><PathStop status="mastered" word={t('mark.mastered')} name={t('s10.l3')} {course} step={3} /><small>mastered</small></div>
	<div class="cell">
		<PathStop status="not-started" word={t('mark.notstarted')} name={t('s10.challenge')} {course} step="challenge" needsInternet={t('s10.need')} />
		<small>Challenge, needs internet once</small>
	</div>
	<div class="cell">
		<PathStop status="locked" word={t('mark.locked')} name={t('s10.final')} {course} step="final-quest" opens={t('s10.opens.all')} />
		<small>Final Quest, locked</small>
	</div>
	{#each looks as look (look)}
		<div class="cell">
			<PathStop status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} {course} step={2} {look} />
			<small>{look}</small>
		</div>
	{/each}
</div>
