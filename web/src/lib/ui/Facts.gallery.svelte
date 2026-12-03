<script lang="ts">
	// Gallery entry of Facts: a list of icon and line, with heads, the big form, and the tiles.
	import Facts from './Facts.svelte';

	let { t }: { t: (key: string, slots?: Record<string, number>) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Facts
			items={[
				{ icon: 'users', text: t('s92.rows') },
				{ icon: 'list-checks', text: t('s92.cols') },
				{ icon: 'user-minus', text: t('s92.removed') }
			]}
		/>
		<small>a list</small>
	</div>
	<div class="cell">
		<Facts
			items={[
				{ icon: 'users', head: t('s51.class.h'), text: t('cl.name') },
				{ icon: 'graduation-cap', head: t('s51.teacher.h'), text: t('cl.teacher') }
			]}
		/>
		<small>with heads</small>
	</div>
	<div class="cell">
		<Facts big items={[{ icon: 'sparkles', text: t('s15b.points', { points: 40 }) }]} />
		<small>big</small>
	</div>
	<div class="cell">
		<Facts
			tiles
			items={[
				{ icon: 'star', head: t('s35.stars', { n: 14 }), text: t('s35.stars.of', { total: 36 }) },
				{ icon: 'trophy', head: t('s35.points', { n: 320 }), text: t('s35.points.best') },
				{ icon: 'award', head: t('s35.badges', { n: 2 }), text: t('s35.badges.of', { total: 6 }) }
			]}
		/>
		<small>tiles</small>
	</div>
</div>
