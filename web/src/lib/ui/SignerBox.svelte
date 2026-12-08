<script lang="ts">
	// The signer's video, photo or demo (design-system.md § Part B). No sign is ever drawn (FR-21): until the reviewed
	// FSL video exists it is a grey box that says what it stands for. Half speed is said in words (FR-132).
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';
	import Loading from './Loading.svelte';

	type Props = {
		/** What the box stands for ("Signer video: Thank you"), or the words of a loading or missing state. */
		text: string;
		kind?: 'video' | 'photo' | 'demo';
		/** Relative or root-relative image path for a photo or Sign Check demo; absent shows the placeholder. */
		photoSrc?: string;
		/** half: half speed is on. missing: the video needs the internet once (the words say what to do). */
		state?: 'rest' | 'half' | 'loading' | 'missing';
		/** The small box inside a Match option. */
		small?: boolean;
		/** missing: the words of a small "Try again" inside the box, and what it does. */
		retryLabel?: string;
		onretry?: () => void;
	};
	let { text, kind = 'video', photoSrc, state = 'rest', small = false, retryLabel, onretry }: Props = $props();
	const photoUrl = $derived(
		photoSrc &&
			(kind === 'photo' || kind === 'demo') &&
			state === 'rest' &&
			!photoSrc.startsWith('//') &&
			!/^[a-z][a-z0-9+.-]*:/i.test(photoSrc)
			? photoSrc.startsWith('/')
				? photoSrc
				: `/${photoSrc}`
			: undefined
	);
</script>

{#if state === 'loading'}
	<div class="signer locked" class:small><Loading {text} /></div>
{:else if state === 'missing'}
	<div class="signer locked missing" class:small data-status="missing"><Icon name="wifi-off" /><span>{text}</span>
		{#if retryLabel}<Button kind="second" icon="refresh-cw" label={retryLabel} onclick={onretry} />{/if}
	</div>
{:else if photoUrl}
	<img class="signer signer-photo" class:small src={photoUrl} alt={text} />
{:else}
	<div
		class="signer"
		class:small
		role="img"
		aria-label={text}
		data-status={state === 'half' ? 'half-speed' : undefined}
	>
		<Icon name={state === 'half' ? 'timer' : kind === 'photo' ? 'user' : 'video'} /><span>{text}</span>
	</div>
{/if}

<style>
	.signer {
		display: grid;
		place-content: center;
		justify-items: center;
		gap: var(--space-2);
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0;
		aspect-ratio: 4 / 3; /* grows taller when the text is large: no overflow is set, so nothing is cut */
		padding: var(--space-3);
		border-radius: var(--radius-md);
		background: var(--c-text-2);
		color: var(--c-on-primary);
		font-weight: var(--weight-strong);
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.signer > :global(.icon svg) {
		inline-size: 2.5rem;
		block-size: 2.5rem;
	}
	.locked {
		background: var(--c-locked);
		color: var(--c-on-locked);
	}
	.locked :global(.loading p) {
		color: inherit;
	}
	.missing {
		border: 0.1875rem dashed var(--c-locked-edge);
	}
	.small {
		inline-size: 5rem;
		flex: none;
		padding: var(--space-1);
		font-size: var(--text-sm);
	}
	.small > :global(.icon svg) {
		inline-size: 1.5rem;
		block-size: 1.5rem;
	}
	.signer-photo {
		display: block;
		background: var(--c-surface);
		color: var(--c-text);
		padding: 0;
		object-fit: contain;
	}
</style>
