<script lang="ts">
	// The sign card of Learn (design-system.md § Part B): the signer box with half speed (FR-132), the meaning with
	// one tap for the other two languages (FR-19), the three how-to lines and the common mistake (FR-27), and
	// "Also signed as" only where the FSL reviewer recorded a variant. The video sits above the words on a phone and
	// beside them when the card has room.
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';
	import Note from './Note.svelte';
	import SignerBox from './SignerBox.svelte';

	type Line = { head: string; text: string };
	type Props = {
		signer: {
			text: string;
			kind?: 'video' | 'photo' | 'demo';
			photoSrc?: string;
			state?: 'rest' | 'half' | 'loading' | 'missing';
			retryLabel?: string;
			onretry?: () => void;
		};
		/** The half-speed toggle's words; it is chosen while half speed is on. Left out for a photo. */
		halfLabel?: string;
		half?: boolean;
		pauseLabel?: string;
		/** The meaning in the user's language. */
		meaning: string;
		/** "2 more languages": the words of the tap that shows the other two. */
		moreLabel: string;
		/** The meaning in the other two languages, each with its language's name. */
		others: { lang: string; text: string }[];
		/** The meaning starts open (the gallery shows it so). */
		open?: boolean;
		/** Hand shape, where, movement. */
		howto: Line[];
		mistake?: Line;
		also?: Line;
		onhalf?: () => void;
		onpause?: () => void;
	};
	let { signer, halfLabel, half = false, pauseLabel, meaning, moreLabel, others, open = false, howto, mistake, also, onhalf, onpause }: Props =
		$props();
</script>

<article class="signcard">
	<div class="grid">
		<div class="col">
			<SignerBox {...signer} />
			{#if halfLabel || pauseLabel}
				<div class="tools">
					{#if halfLabel}<Button kind="second" icon="timer" label={halfLabel} chosen={half} onclick={onhalf} />{/if}
					{#if pauseLabel}<Button kind="second" icon="pause" label={pauseLabel} onclick={onpause} />{/if}
				</div>
			{/if}
		</div>
		<div class="col">
			<details class="meaning" {open}>
				<summary
					><span>{meaning}</span>
					<span class="more"><Icon name="languages" />{moreLabel}<span class="chev"><Icon name="chevron-right" /></span></span></summary
				>
				<dl>
					{#each others as other (other.lang)}
						<div><dt>{other.lang}</dt><dd>{other.text}</dd></div>
					{/each}
				</dl>
			</details>
			<ol class="howto">
				{#each howto as line, i (line.head)}
					<li><span class="n">{i + 1}</span><span><b>{line.head}</b> {line.text}</span></li>
				{/each}
			</ol>
			{#if mistake}<Note kind="mistake" head={mistake.head} text={mistake.text} />{/if}
			{#if also}<Note head={also.head} text={also.text} />{/if}
		</div>
	</div>
</article>

<style>
	.signcard {
		container-type: inline-size;
		box-sizing: border-box;
		inline-size: 100%; /* a size container has no width of its own, so it would shrink to its padding */
		min-inline-size: 0;
		padding: var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		box-shadow: var(--shadow-card);
	}
	/* minmax(0, 1fr): a 4:3 box with tall text must not widen its column through the ratio (200% text). */
	.grid,
	.col {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-items: start;
		min-inline-size: 0;
	}
	.col {
		gap: var(--space-3);
	}
	/* Side by side, the video stops at 26rem so the words beside it reach about as far down (audit L394); the words
	   keep at least 20rem. */
	@container (min-width: 40em) {
		.grid {
			grid-template-columns: minmax(0, 26rem) minmax(20rem, 1fr);
		}
	}
	.tools {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}
	.meaning {
		border-radius: var(--radius-md);
		background: var(--c-bg-2);
	}
	summary {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2);
		min-block-size: var(--tap-min);
		padding: var(--space-2) var(--space-4);
		border-radius: var(--radius-md);
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
		overflow-wrap: anywhere;
		hyphens: auto;
		list-style: none;
		cursor: pointer;
	}
	summary::-webkit-details-marker {
		display: none;
	}
	summary:focus-visible {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.more {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		margin-inline-start: auto;
		color: var(--c-link);
		font: var(--weight-strong) var(--text-sm) / var(--leading-tight) var(--font-body);
	}
	.chev {
		display: inline-flex;
		transition: rotate var(--dur-move) var(--ease-out);
	}
	.meaning[open] .chev {
		rotate: 90deg;
	}
	dl {
		display: grid;
		gap: var(--space-1);
		margin: 0;
		padding: 0 var(--space-4) var(--space-3);
	}
	dl div {
		display: flex;
		flex-wrap: wrap;
		gap: 0 var(--space-2);
		overflow-wrap: anywhere;
	}
	dt {
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
	}
	dd {
		margin: 0;
	}
	.howto {
		display: grid;
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	.howto li {
		display: grid;
		grid-template-columns: auto minmax(0, 1fr);
		gap: var(--space-2);
		align-items: start;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.n {
		display: grid;
		place-items: center;
		inline-size: 1.75rem;
		block-size: 1.75rem;
		border-radius: 50%;
		background: var(--c-island-1);
		font-weight: var(--weight-strong);
	}
</style>
