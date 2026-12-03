<script lang="ts">
	import IslandMap from './IslandMap.svelte';
	import Island from './Island.svelte';
	import { islandArt } from './map.ts';
	let { t }: { t: (key: string) => string } = $props();
	let paused = $state(false);
	const art = (n: number) => islandArt('fsl-alphabet', n);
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
</div>
