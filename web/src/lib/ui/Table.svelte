<script lang="ts" module>
	import type { Mark } from './mark.ts';

	/** A row button, such as "Remove" or "Open". Every row button is quiet and compact; the strong button lives only in
	 * the confirm Sheet it opens (OS-2). `warn` (a step that changes a student) keeps the warm word colour. `note` is a
	 * short line under the button saying what it does ("Takes the student out of this class."). */
	export type CellAction = {
		label: string;
		icon?: string;
		kind?: 'warn';
		off?: boolean;
		note?: string;
		onclick?: () => void;
	};
	/** A cell: plain words, or marks (each an icon and words) and a count bar with one or more row buttons after them.
	 * A score mark ("8 of 10 right") takes the `trophy` icon, never the star, which means lesson stars and Mastered.
	 * The bar is a ProgressBar: its words ("3 of 5 students done") above it, never a percent (FR-108). `under` puts the
	 * row buttons under the marks instead of beside them, so a column of results stays as narrow as its widest line
	 * (SCR-87's "1 Skipped (camera)" under the score). `beside` puts a cell of one row button beside the row's name in the
	 * card, so the name and its button share the card's first line (SCR-75's Remove). */
	export type Cell =
		| string
		| { marks?: Mark[]; progress?: { value: number; max: number; text: string }; action?: CellAction | CellAction[]; under?: boolean; beside?: boolean };
	export type Row = { head: string; cells: Cell[] };
</script>

<script lang="ts">
	// A table of students or results (Modern Web Guidance: responsive table). From 37.5em of its own width it is a real
	// table; under that each row is one card, the header row is hidden and every value shows its column's name on the
	// same line, so nothing scrolls sideways (NFR-37). It follows its own width, so it is right in any frame. Row buttons
	// sit at the end of their cell, so in the last column they line up on the right of every row.
	import Button from './Button.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import ProgressBar from './ProgressBar.svelte';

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
				<tr class:split={row.cells.some((cell) => typeof cell === 'object' && cell.beside)}>
					<th scope="row">{row.head}</th>
					{#each row.cells as cell, c (c)}
						<td class:beside={typeof cell === 'object' && cell.beside}>
							<!-- A cell of only buttons needs no name in the card: the buttons say what they do. -->
							{#if cell !== '' && (typeof cell === 'string' || cell.marks?.length || cell.progress)}<span class="label">{columns[c + 1]}</span>{/if}
							{#if typeof cell === 'string'}
								<span>{cell}</span>
							{:else}
								<span class="stack" class:under={cell.under}>
									{#each cell.marks ?? [] as mark, m (m)}<InlineStatus inline {...mark} />{/each}
									{#if cell.progress}<span class="bar"><ProgressBar {...cell.progress} /></span>{/if}
									{#if cell.action}
										<span class="acts">
											{#each [cell.action].flat() as { kind, note, ...action }, a (a)}
												<span class="act" class:warn={kind === 'warn'}>
													<Button kind="quiet" {...action} />{#if note}<span class="note">{note}</span>{/if}
												</span>
											{/each}
										</span>
									{/if}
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
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-1) var(--space-3);
	}
	/* A grid is as wide as its widest line, where a wrapping row is as wide as all its parts side by side. */
	.stack.under {
		display: grid;
		justify-items: start;
	}
	.under .acts {
		margin-inline-start: 0;
	}
	/* The bar keeps a readable length beside its words; a row button after it wraps under it when the cell is narrow. */
	.bar {
		flex: 1 1 10rem;
	}
	.acts {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
		margin-inline-start: auto; /* after marks, at the cell's end, so the buttons line up row under row */
	}
	.acts:only-child {
		margin-inline-start: 0; /* a cell of only buttons starts under its column's name */
	}
	/* A button with its line under it: the pair takes the button's place in the row. */
	.act {
		display: grid;
		gap: var(--space-1);
		justify-items: start;
	}
	.note {
		justify-self: stretch;
		font-size: var(--text-sm);
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	.warn :global(.btn.quiet) {
		--btn-fg: var(--c-miss);
	}
	/* As a real table, heads and buttons keep whole words, so a column is never one letter wide ("Ope/n"). */
	@container (min-width: 37.5em) {
		th,
		td :global(.btn) {
			overflow-wrap: normal;
			hyphens: manual;
		}
		/* A row button stays on one line ("Gipasar sa magtutudlo"); several buttons wrap as whole buttons. */
		td :global(.btn) {
			white-space: nowrap;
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
		/* "Joined Nov 20": the name and its value share a line, and wrap only when they must. */
		td {
			display: flex;
			flex-wrap: wrap;
			align-items: baseline;
			column-gap: var(--space-2);
		}
		.label {
			display: block;
			font-weight: var(--weight-strong);
			color: var(--c-text-2);
		}
		.acts {
			margin-inline-start: 0;
		}
		/* The name and its one row button share the card's first line; every other value goes full width under them. */
		.split {
			grid-template-columns: minmax(0, 1fr) auto;
			column-gap: var(--space-3);
		}
		.split > * {
			grid-column: 1 / -1;
		}
		/* The name sits level with its button, whatever the line under the button adds. */
		.split > th {
			display: flex;
			grid-column: 1;
			align-self: start;
			align-items: center;
			min-block-size: var(--tap-min);
		}
		.split > .beside {
			grid-column: 2;
			grid-row: 1;
		}
		.beside .note {
			contain: inline-size; /* the line wraps under its button and never takes the name's room */
		}
	}
</style>
