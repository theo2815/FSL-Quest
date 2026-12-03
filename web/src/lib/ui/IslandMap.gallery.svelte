<script lang="ts">
	import IslandMap from './IslandMap.svelte';
	import Island from './Island.svelte';
	import { islandArt } from './map.ts';
	let { t }: { t: (key: string) => string } = $props();
	let paused = $state(false);
	const art = (n: number) => islandArt('fsl-alphabet', n);
	// The chart variant (IM-11): Home's four courses, each its first island along the route (D18-3).
	const COURSES = [
		['course.alphabet', 'fsl-alphabet'],
		['course.everyday', 'everyday-fsl'],
		['course.school', 'fsl-for-school'],
		['course.health', 'fsl-for-healthcare']
	] as const;
	const WORDS = { locked: 'mark.locked', 'not-started': 'mark.notstarted', 'in-progress': 'mark.inprogress', completed: 'mark.completed' } as const;
	type Course = keyof typeof WORDS;
	const CHARTS: { name: string; status: Course[]; current?: number }[] = [
		{ name: 'chart: first visit, FSL Alphabet open, three locked (Home says the unlock rule once under the chart)', status: ['not-started', 'locked', 'locked', 'locked'] },
		{ name: 'chart: current, you are in Everyday FSL', status: ['completed', 'in-progress', 'not-started', 'not-started'], current: 1 },
		{ name: 'chart: locked, FSL Alphabet in progress (Home says the rule under the chart)', status: ['in-progress', 'locked', 'locked', 'locked'], current: 0 }
	];
</script>

<div class="frames">
	<div class="cell">
		<div class="shot">
			<IslandMap {paused} onTogglePause={() => (paused = !paused)} pauseLabel={t('s10.motion.pause')} playLabel={t('s10.motion.play')}>
				<Island status="completed" word={t('mark.completed')} name={t('s10.l1')} art={art(1)} prop="palm" />
				<Island status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} art={art(2)} next={t('mark.next')} prop="flag" bao />
				<Island status="locked" word={t('mark.locked')} name={t('s10.l3')} art={art(3)} opens={t('s10.opens.l2')} />
				<Island status="locked" word={t('mark.locked')} name={t('s10.challenge')} art="challenge.svg" opens={t('s10.opens.l3')} />
				<Island status="locked" word={t('mark.locked')} name={t('s10.final')} art="final-quest.svg" opens={t('s10.opens.all')} />
			</IslandMap>
		</div>
		<small>route: FSL Alphabet halfway, Bao on the next island (press Pause motion to pause)</small>
	</div>
	{#each CHARTS as chart (chart.name)}
		<div class="cell">
			<div class="shot">
				<IslandMap chart>
					{#each COURSES as [title, course], i (course)}
						<Island
							status={chart.status[i]}
							word={t(WORDS[chart.status[i]])}
							name={t(title)}
							art={islandArt(course, 1)}
							opens={t('course.opens')}
							next={chart.current === i ? t('mark.next') : undefined}
						/>
					{/each}
				</IslandMap>
			</div>
			<small>{chart.name}</small>
		</div>
	{/each}
</div>
