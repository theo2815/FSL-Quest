<script lang="ts">
	// Quick Quiz: Match (design-system.md § Part B; FR-28). Signs on the left, meanings on the right, two columns at
	// every width; the rows line up across the columns. Tap a sign, then its meaning: the first tap stays chosen.
	import QuizOption, { type OptionState } from './QuizOption.svelte';
	import SignerBox from './SignerBox.svelte';

	type Item = { text: string; state?: OptionState; mark?: string; chosen?: boolean; kind?: 'photo' | 'video'; photoSrc?: string };
	type Props = {
		/** Each sign: `text` names its small signer box ("Sign 1"); `kind` is its picture, a photo unless set. */
		signs: Item[];
		meanings: Item[];
		onpick?: (side: 'sign' | 'meaning', index: number) => void;
	};
	let { signs, meanings, onpick }: Props = $props();
	const rows = $derived(Math.max(signs.length, meanings.length));
</script>

<div class="match" style:--rows={rows}>
	<ul>
		{#each signs as sign, i (sign.text)}
			<li>
				<QuizOption state={sign.state} mark={sign.mark} chosen={sign.chosen} onpick={() => onpick?.('sign', i)}>
					<SignerBox small kind={sign.kind ?? 'photo'} text={sign.text} photoSrc={sign.photoSrc} />
				</QuizOption>
			</li>
		{/each}
	</ul>
	<ul>
		{#each meanings as meaning, i (meaning.text)}
			<li>
				<QuizOption label={meaning.text} state={meaning.state} mark={meaning.mark} chosen={meaning.chosen} onpick={() => onpick?.('meaning', i)} />
			</li>
		{/each}
	</ul>
</div>

<style>
	.match {
		display: grid;
		grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
		grid-template-rows: repeat(var(--rows), auto);
		gap: var(--space-3);
		inline-size: 100%;
		max-inline-size: 40rem; /* on a laptop a cell stays near the size of its tile */
	}
	ul {
		display: grid;
		grid-row: 1 / -1;
		grid-template-rows: subgrid;
		margin: 0;
		padding: 0;
		list-style: none;
	}
	li {
		display: grid;
		min-inline-size: 0;
	}
	/* A sign option is the small box with its mark under it, so two columns still fit at 320 px. */
	li :global(.option) {
		padding: var(--space-2);
	}
	/* The sign fills its cell, up to 12rem, so a hand shape can be seen (it was 5rem; OS-4). */
	li :global(.signer.small) {
		inline-size: 100%;
		max-inline-size: 12rem;
	}
	/* A mark can take two lines in a cell ("Hindi magkapareha"), so both are kept free and the rows never grow. */
	li :global(.mark) {
		min-block-size: 2.5em;
	}
</style>
