<script lang="ts">
	// Gallery entry of RewardBurst: it pops in once (still under reduced motion), and the still picture itself.
	import RewardBurst from './RewardBurst.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><RewardBurst word={t('s21.word')} line={t('s21.line', { sign: 'A' })} /><small>plays once</small></div>
	<div class="cell"><RewardBurst still word={t('s31a.title')} line={t('s31a.line', { n: 18, total: 20 })} /><small>still: what reduced motion shows</small></div>
	<div class="cell"><RewardBurst still icon="star" word={t('s28a.title')} /><small>still: Challenge mastered (SCR-28a)</small></div>
	<div class="cell"><RewardBurst still icon="graduation-cap" word={t('s32.word')} /><small>still: the longest single reward word (SCR-32)</small></div>
</div>
