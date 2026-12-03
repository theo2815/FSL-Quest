<script lang="ts">
	// A form field with its label, a hint and its error. The error says what happened and what to do, with no code
	// (NFR-33), and shows only after the user has left the field, never while typing or on first open. The screen
	// decides whether the value is wrong (it hands in `error`); the field decides when to show it.
	import InlineStatus from './InlineStatus.svelte';

	type Props = {
		label: string;
		/** text, search, number, date, time, long (several lines; its hint is the count line), name (a class, lesson or
		    exam name: one line that never takes a line break), code (the class code). */
		kind?: 'text' | 'search' | 'number' | 'date' | 'time' | 'long' | 'name' | 'code';
		value?: string;
		hint?: string;
		/** What is wrong and what to do. Shown once the user has left the field. */
		error?: string;
		/** The user has already left the field, so a sample state shows its error at once. */
		left?: boolean;
		/** The value in words, under the field, such as "Thu, Dec 10" under a date (AF-16). */
		words?: string;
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
		words,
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
		[words && `${id}-words`, hint && `${id}-hint`, shown && `${id}-error`, off && `${id}-off`].filter(Boolean).join(' ') || undefined
	);
	const code = $derived(kind === 'code');

	function input(event: Event) {
		const box = event.currentTarget as HTMLInputElement | HTMLTextAreaElement;
		// A name never holds a line break: a pasted one (or a phone keyboard's Enter, which can skip keydown) becomes a
		// space, and the cursor stays where it was (AF-10).
		if (kind === 'name' && /[\r\n]/.test(box.value)) {
			const flat = (text: string) => text.replace(/\r?\n|\r/g, ' ');
			const at = flat(box.value.slice(0, box.selectionStart ?? box.value.length)).length;
			box.value = flat(box.value);
			box.setSelectionRange(at, at);
		}
		value = box.value;
		oninput?.(value);
	}
</script>

<div class="field" class:wide={wide || kind === 'long' || kind === 'name'}>
	<label class="label" for={id}>{label}</label>
	{#if kind === 'long' || kind === 'name'}
		<!-- A name is a one-line box, not an input: an input hides the end of a long name at 320 px and 200% text (the
		     overflow check of UB-52), so this box wraps instead and grows a line only when the name needs one (AF-10).
		     data-value feeds the hidden copy that sets that height where field-sizing is missing (Firefox). -->
		<div class="grow" data-value={kind === 'name' ? value : undefined}>
		<textarea
			{id}
			class="input {look ? `is-${look}` : ''}"
			class:name={kind === 'name'}
			rows={kind === 'name' ? 1 : 3}
			{value}
			{maxlength}
			disabled={!!off}
			aria-invalid={shown ? 'true' : undefined}
			aria-describedby={described}
			{autocomplete}
			oninput={input}
			onkeydown={(e) => kind === 'name' && e.key === 'Enter' && !e.isComposing && e.preventDefault()}
			onblur={() => (gone = true)}
		></textarea>
		</div>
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
	{#if words}<span class="words" id="{id}-words">{words}</span>{/if}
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
		align-content: start; /* stretched beside a taller field, the rows stay at the top (AF-16) */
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
	/* The value in words, in ink: the field's own numbers can be read two ways ("12/10/2026"; AF-16). */
	.words {
		margin-block-start: var(--space-1);
		font-weight: var(--weight-strong);
	}
	.words + .hint {
		margin-block-start: 0;
	}
	.hint {
		margin-block-start: var(--space-1); /* with the grid gap, 8 px under the field (AF-9) */
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	.input,
	.grow[data-value]::after {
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
	textarea.name {
		resize: none;
		field-sizing: content;
	}
	/* The name box grows with the name: by field-sizing where the browser has it, and everywhere by a hidden copy of the
	   name in the same grid cell, which stretches the box to its height (Firefox has no field-sizing yet; AF-10 fix). */
	.grow {
		display: grid;
	}
	.grow > textarea,
	.grow[data-value]::after {
		grid-area: 1 / 1;
	}
	.grow[data-value]::after {
		content: attr(data-value) ' ';
		visibility: hidden;
		white-space: pre-wrap;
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
