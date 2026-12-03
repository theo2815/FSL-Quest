<script lang="ts">
	// Gallery entry of ListRow: the whole row as one control (rest, hover, focus, pressed), off with its reason, a
	// teacher's row, plain rows with a status, notes and buttons (quiet row buttons, each with its line under it), and
	// flat rows inside a card, and a lesson row with its stars inside.
	import Button from './Button.svelte';
	import Group from './Group.svelte';
	import ListRow from './ListRow.svelte';
	import Stars from './Stars.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
	const open = () => {};
	const notStarted = $derived({ icon: 'circle', status: 'not-started', text: t('mark.notstarted') });
</script>

<div class="states">
	<div class="cell">
		<ListRow icon="book-open" title={t('cl.l1')} notes={[t('s53.l1.meta', { date: 'Dec 5' })]} status={notStarted} onopen={open} />
		<small>rest: the whole row opens</small>
	</div>
	{#each looks as look (look)}
		<div class="cell">
			<ListRow icon="book-open" title={t('cl.l1')} notes={[t('s53.l1.meta', { date: 'Dec 5' })]} status={notStarted} onopen={open} {look} />
			<small>{look}</small>
		</div>
	{/each}
	<div class="cell">
		<ListRow
			icon="book-open"
			title={t('cl.l2')}
			notes={[t('s53.l2.meta', { date: 'Nov 30' })]}
			status={{ icon: 'triangle-exclamation-point', status: 'late', tone: 'miss', text: t('s53.late') }}
			onopen={open}
		/>
		<small>late</small>
	</div>
	<div class="cell">
		<ListRow title={t('s36.r2')} onopen={open}>
			{#snippet below()}<Stars small count={2} text={t('stars.2')} />{/snippet}
		</ListRow>
		<small>stars inside the row</small>
	</div>
	<div class="cell">
		<ListRow
			icon="list-checks"
			title={t('cl.e1')}
			notes={[t('s53.e1.meta', { date: 'Dec 8, 9:00 AM' })]}
			off
			status={{ icon: 'download', status: 'not-downloaded', text: t('s10.need') }}
		/>
		<small>off, with its reason</small>
	</div>
	<div class="cell">
		<ListRow
			icon="sparkles"
			title={t('s36.shuffle')}
			text={t('s36.shuffle.text')}
			notes={[t('s36.nopoints')]}
			onopen={open}
		/>
		<small>a way to practise</small>
	</div>
	<div class="cell">
		<ListRow
			icon="book-open"
			calm
			title={t('cl.l1')}
			notes={[t('s53.l1.meta', { date: 'Dec 5' })]}
			status={{ icon: 'eye', status: 'published', text: t('s73b.l1.st') }}
			onopen={open}
		/>
		<small>a teacher's row</small>
	</div>
	<div class="cell">
		<ListRow title={t('s58.i1', { n: 3 })} status={{ icon: 'x', status: 'miss', tone: 'miss', text: t('s13.miss', { answer: 'B' }) }} />
		<small>an item with a status</small>
	</div>
	<div class="cell">
		<ListRow title={t('s58.i4', { n: 4, sign: 'A' })} status={{ icon: 'x', status: 'not-passed', tone: 'miss', text: t('mark.notpassed') }}>
			<Button kind="second" icon="flag" label={t('s57.flag')} />
		</ListRow>
		<small>with a button</small>
	</div>
	<div class="cell">
		<ListRow
			title={t('s58.i4', { n: 5, sign: 'C' })}
			status={{ icon: 'camera-off', status: 'skipped', tone: 'miss', text: t('s58.skipped') }}
			actions={[
				{ icon: 'eye-off', label: t('s88b.excuse'), note: t('s88b.excuse.why') },
				{ icon: 'refresh-cw', label: t('s88b.redo'), note: t('s88b.redo.why') }
			]}
		/>
		<small>two row buttons, each with its line</small>
	</div>
	<div class="cell">
		<Group title={t('cl.e1')} icon="list-checks">
			<ListRow flat title={t('s58.i4', { n: 4, sign: 'A' })} status={{ icon: 'circle-check', status: 'teacher-pass', tone: 'right', text: t('s61.tpass') }} notes={[t('s61.tpass.why')]} />
			<ListRow flat title={t('s58.i4', { n: 6, sign: 'E' })} status={{ icon: 'circle-dashed', status: 'excused', text: t('s61.excused') }} />
		</Group>
		<small>flat: rows inside a card, a line above each</small>
	</div>
</div>
