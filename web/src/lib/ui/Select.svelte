<script lang="ts">
	// One choice of many short ones, such as a letter: the browser's own pick list, so a phone shows its own picker.
	type Props = {
		label: string;
		options: { value: string; text: string }[];
		value: string;
		off?: boolean;
		/** Gallery only: show the focus look standing still. */
		look?: 'focus';
		onchange: (value: string) => void;
	};
	let { label, options, value, off = false, look, onchange }: Props = $props();
	const id = $props.id();
</script>

<div class="field">
	<label for={id}>{label}</label>
	<select {id} class={look ? `is-${look}` : ''} {value} disabled={off} onchange={(e) => onchange(e.currentTarget.value)}>
		{#each options as option (option.value)}<option value={option.value}>{option.text}</option>{/each}
	</select>
</div>

<style>
	.field {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-1);
		min-inline-size: 0;
		color: var(--c-text);
		overflow-wrap: anywhere;
	}
	label {
		font-weight: var(--weight-strong);
	}
	select {
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0;
		min-block-size: var(--tap-min);
		margin: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-text-2);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--text-md) / var(--leading-body) var(--font-body);
	}
	select:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	select:disabled {
		border-style: dashed;
		border-color: var(--c-locked-edge);
		background: var(--c-locked);
		color: var(--c-on-locked);
		cursor: not-allowed;
	}
</style>
