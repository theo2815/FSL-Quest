<script lang="ts">
	// A badge (FR-58): its medal, its name, the rule that earns it, and its state in an icon and words.
	import Icon from './Icon.svelte';

	type Props = {
		earned: boolean;
		name: string;
		rule: string;
		/** "Earned" or "Not yet". */
		state: string;
		icon?: string;
	};
	let { earned, name, rule, state, icon = 'award' }: Props = $props();
</script>

<div class="badge" class:earned data-status={earned ? 'earned' : 'not-earned'}>
	<span class="medal"><Icon name={earned ? icon : 'lock'} /></span>
	<span class="name">{name}</span>
	<span class="rule">{rule}</span>
	<span class="state"><Icon name={earned ? 'circle-check' : 'circle'} /><span>{state}</span></span>
</div>

<style>
	.badge {
		display: grid;
		justify-items: center;
		align-content: start;
		gap: var(--space-2);
		inline-size: 11rem;
		max-inline-size: 100%;
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.medal {
		display: grid;
		place-items: center;
		box-sizing: border-box;
		inline-size: 5rem;
		block-size: 5rem;
		border: 0.1875rem dashed var(--c-locked-edge);
		border-radius: 50%;
		background: var(--c-locked);
		color: var(--c-on-locked);
	}
	.earned .medal {
		border: 0.1875rem solid var(--c-action-press);
		background: var(--c-action);
		color: var(--c-on-action);
		box-shadow: 0 var(--press-depth) 0 var(--c-action-press);
	}
	.medal :global(.icon svg) {
		inline-size: 2.5rem;
		block-size: 2.5rem;
	}
	.name {
		font: 400 var(--text-lg) / var(--leading-tight) var(--font-display);
	}
	.rule {
		font-size: var(--text-sm);
		color: var(--c-text-2);
	}
	.state {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		font-weight: var(--weight-strong);
	}
	.earned .state {
		color: var(--c-right);
	}
</style>
