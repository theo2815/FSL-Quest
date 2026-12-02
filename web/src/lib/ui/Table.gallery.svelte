<script lang="ts">
	// Gallery entry of Table: a real table where it has 37.5em or more, one card per row under that. Each table is shown
	// full width and in a phone-wide box, so both forms are seen at every window width.
	import Table, { type Row } from './Table.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();

	const students: Row[] = $derived(
		[
			['tc.ana', 'tc.d20'],
			['tc.bea', 'tc.d20'],
			['tc.jun', 'tc.d21']
		].map(([name, joined]) => ({
			head: t(name),
			cells: [t(joined), { action: { label: t('btn.remove'), icon: 'user-minus', kind: 'warn' as const } }]
		}))
	);
	const results: Row[] = $derived([
		{
			head: t('tc.ana'),
			cells: [
				t('tr.a1of2', { n: 1, total: 2 }),
				{ marks: [{ icon: 'star', status: 'best', text: t('s57.res', { n: 8, total: 10 }) }] },
				{ marks: [{ icon: 'camera-off', status: 'skipped', text: t('s87.skip1', { n: 1 }) }], action: { label: t('s88.open'), icon: 'eye' } }
			]
		},
		{
			head: t('tc.bea'),
			cells: [t('tr.a1of2', { n: 2, total: 2 }), { marks: [{ icon: 'star', status: 'best', text: t('s57.res', { n: 9, total: 10 }) }] }, '']
		}
	]);
	const items: Row[] = $derived([
		{
			head: t('tc.jun'),
			cells: [
				{ marks: [{ icon: 'camera-off', status: 'skipped', text: t('s58.skipped') }] },
				{
					action: [
						{ label: t('s88b.excuse'), icon: 'circle-dashed' },
						{ label: t('s88b.redo'), icon: 'refresh-cw' },
						{ label: t('s61.tpass'), icon: 'circle-check' }
					]
				}
			]
		}
	]);
</script>

{#snippet both(caption: string, columns: string[], rows: Row[], name: string)}
	<div class="cell"><Table {caption} {columns} {rows} /><small>{name}: full width</small></div>
	<div class="cell"><div class="phone"><Table {caption} {columns} {rows} /></div><small>{name}: phone width, one card per row</small></div>
{/snippet}

<div class="frames">
	{@render both(t('s71.c1.n'), [t('s75.h.name'), t('s75.h.joined'), t('s75.h.act')], students, 'with a row button')}
	{@render both(
		t('s71.c1.n'),
		[t('s87.h.student'), t('s88.h.att'), t('s88.h.best'), t('s88.h.notes')],
		results,
		'with states and an empty cell'
	)}
	{@render both(t('s87.flags'), [t('s87.h.student'), t('s89.h.item'), t('s88.h.act')], items, 'with several row buttons')}
</div>

<style>
	.phone {
		inline-size: 100%;
		max-inline-size: 22.5rem;
	}
</style>
