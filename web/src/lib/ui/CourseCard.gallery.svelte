<script lang="ts">
	// Gallery entry of CourseCard: rest, hover, focus, pressed, "You are here", course progress, locked, loading; the 4 islands; a class
	// card and a teacher's class card.
	import CourseCard from './CourseCard.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
	const notStarted = $derived([{ icon: 'circle', status: 'not-started', text: t('mark.notstarted') }]);
	const locked = $derived([{ icon: 'lock', status: 'locked', text: t('mark.locked') }]);
</script>

<div class="states rows">
	<div class="cell">
		<CourseCard title={t('course.alphabet')} text={t('course.alphabet.text')} marks={notStarted} />
		<small>rest</small>
	</div>
	{#each looks as look (look)}
		<div class="cell">
			<CourseCard title={t('course.alphabet')} text={t('course.alphabet.text')} marks={notStarted} {look} />
			<small>{look}</small>
		</div>
	{/each}
	<div class="cell">
		<CourseCard
			island={2}
			current
			title={t('course.everyday')}
			text={t('course.everyday.text')}
			marks={[{ icon: 'circle-dot', status: 'in-progress', text: t('mark.inprogress') }]}
		/>
		<small>you are here</small>
	</div>
	<div class="cell">
		<CourseCard
			island={2}
			title={t('course.everyday')}
			text={t('s35.p', { n: 40 })}
			progress={40}
			marks={[{ icon: 'circle-dot', status: 'in-progress', text: t('mark.inprogress') }]}
		/>
		<small>course progress</small>
	</div>
	<div class="cell">
		<CourseCard island={2} locked title={t('course.everyday')} text={t('course.opens')} marks={locked} />
		<small>locked: says what opens it</small>
	</div>
	<div class="cell">
		<CourseCard title={t('course.alphabet')} text={t('course.alphabet.text')} loading={t('signer.loading')} />
		<small>loading</small>
	</div>
	<div class="cell">
		<CourseCard
			island={3}
			title={t('course.school')}
			text={t('course.school.text')}
			marks={[{ icon: 'circle-check', status: 'completed', tone: 'right', text: t('mark.completed') }]}
		/>
		<small>island 3</small>
	</div>
	<div class="cell">
		<CourseCard
			island={4}
			title={t('course.health')}
			text={t('course.health.text')}
			marks={[{ icon: 'star', status: 'mastered', tone: 'right', text: t('mark.mastered') }]}
		/>
		<small>island 4</small>
	</div>
	<div class="cell">
		<CourseCard
			island="class"
			icon="users"
			title={t('cl.name')}
			text={t('s52.by', { name: 'Ms. Lea Cruz' })}
			marks={[
				{ icon: 'book-open', status: 'not-started', text: t('s52.l1', { work: t('cl.l1'), date: 'Dec 5' }) },
				{ icon: 'lock', status: 'not-open', text: t('s52.e1', { work: t('cl.e1'), date: 'Dec 8' }) },
				{ icon: 'download', status: 'downloaded', text: t('s52.ready') }
			]}
		/>
		<small>a class card</small>
	</div>
	<div class="cell">
		<CourseCard
			island="teach"
			icon="graduation-cap"
			title={t('cl.name')}
			text={t('s71.c1.n')}
			marks={[{ icon: 'lock-open', status: 'code-on', text: t('mark.codeon') }]}
		/>
		<small>a teacher's class card</small>
	</div>
</div>

<style>
	/* The cells of one row stretch to its tallest card, as Home's grid does, so the cards show one height per row (AF-23). */
	.states.rows {
		align-items: stretch;
	}
	.rows > :global(.cell) {
		grid-template-rows: 1fr auto;
	}
</style>
