<script lang="ts">
	// Gallery entry of Facts: a list of icon and line, with heads, and the big form.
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
</div>
