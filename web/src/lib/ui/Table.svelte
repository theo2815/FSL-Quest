<script lang="ts" module>
	import type { Mark } from './mark.ts';

	/** A button in a cell, such as "Remove" or "Open". */
	export type CellAction = {
		label: string;
		icon?: string;
		kind?: 'main' | 'second' | 'warn';
		off?: boolean;
		onclick?: () => void;
	};
	/** A cell: plain words, or marks (each an icon and words) with one or more buttons under them. */
	export type Cell = string | { marks?: Mark[]; action?: CellAction | CellAction[] };
	export type Row = { head: string; cells: Cell[] };
</script>

<script lang="ts">
	// A table of students or results (Modern Web Guidance: responsive table). From 37.5em of its own width it is a real
	// table; under that each row is one card, the header row is hidden and every value shows its column's name, so
	// nothing scrolls sideways (NFR-37). It follows its own width, so it is right in any frame.
	import Button from './Button.svelte';
	import InlineStatus from './InlineStatus.svelte';

	type Props = {
		/** What the table holds, such as "5 students". */
		caption: string;
		/** The column names; the first names the row heads (such as "Name"). */
		columns: string[];
		rows: Row[];
	};
	let { caption, columns, rows }: Props = $props();
</script>

<div class="wrap">
	<table>
		<caption>{caption}</caption>
		<thead>
			<tr>{#each columns as column, i (i)}<th scope="col">{column}</th>{/each}</tr>
		</thead>
		<tbody>
			{#each rows as row, r (r)}
				<tr>
					<th scope="row">{row.head}</th>
					{#each row.cells as cell, c (c)}
						<td>
							{#if cell !== ''}<span class="label">{columns[c + 1]}</span>{/if}
							{#if typeof cell === 'string'}
								<span>{cell}</span>
							{:else}
								<span class="stack">
									{#each cell.marks ?? [] as mark, m (m)}<InlineStatus inline {...mark} />{/each}
									{#each [cell.action ?? []].flat() as action, a (a)}<Button kind={action.kind ?? 'second'} {...action} />{/each}
								</span>
							{/if}
						</td>
					{/each}
				</tr>
			{/each}
		</tbody>
	</table>
</div>

<style>
	.wrap {
		container-type: inline-size;
		inline-size: 100%; /* a size container has no width of its own content */
		min-inline-size: 0;
	}
	table {
		inline-size: 100%;
		border-collapse: separate;
		border-spacing: 0;
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	caption {
		padding-block-end: var(--space-2);
		text-align: start;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	th,
	td {
		padding: var(--space-2) var(--space-4);
		text-align: start;
		vertical-align: middle;
		border-block-end: 0.125rem solid var(--c-locked-edge);
	}
	tbody tr:last-child > * {
		border-block-end: 0;
	}
	thead th {
		background: var(--c-bg-2);
		font-weight: var(--weight-strong);
	}
	thead th:first-child {
		border-start-start-radius: calc(var(--radius-lg) - 0.125rem);
	}
	thead th:last-child {
		border-start-end-radius: calc(var(--radius-lg) - 0.125rem);
	}
	tbody th {
		font-weight: var(--weight-strong);
	}
	.label {
		display: none;
	}
	.stack {
		display: inline-grid;
		gap: var(--space-1);
		justify-items: start;
	}
	/* As a real table, heads and buttons keep whole words, so a column is never one letter wide ("Ope/n"). */
	@container (min-width: 37.5em) {
		th,
		td :global(.btn) {
			overflow-wrap: normal;
			hyphens: manual;
		}
	}
	/* Under 37.5em: one card per row, each value with its column's name. */
	@container (max-width: 37.49em) {
		table,
		tbody,
		tr,
		th,
		td,
		caption {
			display: block;
		}
		table {
			border: 0;
			background: none;
		}
		thead {
			display: none;
		}
		tbody {
			display: grid;
			gap: var(--space-3);
		}
		tr {
			display: grid;
			gap: var(--space-2);
			padding: var(--space-3) var(--space-4);
			border: 0.125rem solid var(--c-locked-edge);
			border-radius: var(--radius-md);
			background: var(--c-surface);
		}
		th,
		td {
			padding: 0;
			border: 0;
		}
		tbody th {
			font: 400 var(--text-lg) / var(--leading-tight) var(--font-display);
		}
		.label {
			display: block;
			font-weight: var(--weight-strong);
			color: var(--c-text-2);
		}
		.stack {
			display: grid;
		}
		td :global(.btn) {
			inline-size: 100%;
		}
	}
</style>
