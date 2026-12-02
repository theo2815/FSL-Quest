<script lang="ts">
	// A form field with its label, a hint and its error. The error says what happened and what to do, with no code
	// (NFR-33), and shows only after the user has left the field, never while typing or on first open. The screen
	// decides whether the value is wrong (it hands in `error`); the field decides when to show it.
	import InlineStatus from './InlineStatus.svelte';

	type Props = {
		label: string;
		/** text, search, number, date, time, long (several lines; its hint is the count line), code (the class code). */
		kind?: 'text' | 'search' | 'number' | 'date' | 'time' | 'long' | 'code';
		value?: string;
		hint?: string;
		/** What is wrong and what to do. Shown once the user has left the field. */
		error?: string;
		/** The user has already left the field, so a sample state shows its error at once. */
		left?: boolean;
		/** The field cannot be used now, and why, such as "Creating a class needs internet." */
		off?: string;
		maxlength?: number;
		min?: number;
		max?: number;
		autocomplete?: HTMLInputElement['autocomplete'];
		/** Fills its column past the usual 28rem, for a field in a narrow card (AF-25). */
		wide?: boolean;
		/** Gallery only: show the focus look standing still. */
		look?: 'focus';
		oninput?: (value: string) => void;
	};
	let {
		label,
		kind = 'text',
		value = $bindable(''),
		hint,
		error,
		left = false,
		off,
		maxlength,
		min,
		max,
		autocomplete,
		wide = false,
		look,
		oninput
	}: Props = $props();

	const id = $props.id();
	let gone = $state(false);
	const shown = $derived(!!error && !off && (left || gone));
	const described = $derived(
		[hint && `${id}-hint`, shown && `${id}-error`, off && `${id}-off`].filter(Boolean).join(' ') || undefined
	);
	const code = $derived(kind === 'code');

	function input(event: Event) {
		value = (event.currentTarget as HTMLInputElement | HTMLTextAreaElement).value;
		oninput?.(value);
	}
</script>

<div class="field" class:wide={wide || kind === 'long'}>
	<label class="label" for={id}>{label}</label>
	{#if kind === 'long'}
		<textarea
			{id}
			class="input {look ? `is-${look}` : ''}"
			rows="3"
			{value}
			{maxlength}
			disabled={!!off}
			aria-invalid={shown ? 'true' : undefined}
			aria-describedby={described}
			oninput={input}
			onblur={() => (gone = true)}
		></textarea>
	{:else}
		<input
			{id}
			class="input {look ? `is-${look}` : ''}"
			class:code
			type={code ? 'text' : kind}
			{value}
			maxlength={code ? 6 : maxlength}
			{min}
			{max}
			autocomplete={code ? 'off' : autocomplete}
			autocapitalize={code ? 'characters' : undefined}
			spellcheck={code ? false : undefined}
			disabled={!!off}
			aria-invalid={shown ? 'true' : undefined}
			aria-describedby={described}
			oninput={input}
			onblur={() => (gone = true)}
		/>
	{/if}
	{#if hint}<span class="hint" id="{id}-hint">{hint}</span>{/if}
	{#if shown && error}
		<div id="{id}-error"><InlineStatus icon="triangle-exclamation-point" tone="miss" status="error" text={error} /></div>
	{/if}
	{#if off}
		<div id="{id}-off"><InlineStatus icon="lock" status="off" text={off} /></div>
	{/if}
</div>

<style>
	.field {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-1);
		inline-size: 100%;
		max-inline-size: 28rem;
		color: var(--c-text);
		overflow-wrap: anywhere;
	}
	.wide {
		max-inline-size: none;
	}
	.label {
		font-weight: var(--weight-strong);
	}
	.hint {
		margin-block-start: var(--space-1); /* with the grid gap, 8 px under the field (AF-9) */
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	.input {
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0; /* a date field has a wide built-in minimum; at 200% text it pushed the page sideways (UI-12) */
		min-block-size: var(--tap-min);
		margin: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-text-2);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--text-md) / var(--leading-body) var(--font-body);
	}
	textarea.input {
		resize: vertical;
	}
	.input:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.input[aria-invalid='true'] {
		border: 0.1875rem solid var(--c-miss);
	}
	.input:disabled {
		border-style: dashed;
		border-color: var(--c-locked-edge);
		background: var(--c-locked);
		color: var(--c-on-locked);
		cursor: not-allowed;
	}
	/* The class code: large and spaced, so each letter can be read and checked (FR-72). An input cannot wrap, so the
	   mockup's 16rem box and 0.3em spacing cut the last letter off at 320 px and 200% text (UB-14 overflow check): the
	   size now follows the field's own width, up to the screen-title size. */
	.field {
		container-type: inline-size;
	}
	.code {
		font: 400 min(var(--text-2xl), 9cqi) / var(--leading-tight) var(--font-display);
		letter-spacing: 0.15em;
		text-transform: uppercase;
	}
</style>
