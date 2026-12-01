<script lang="ts" module>
	// Each state's mark, so the same state looks the same on every screen (design-system.md § Components).
	const MARKS = {
		offline: 'wifi-off', // FR-125
		'backed-up': 'cloud-check', // FR-126
		waiting: 'refresh-cw', // FR-126
		'on-phone': 'smartphone',
		'ready-offline': 'download',
		'needs-internet': 'wifi-off',
		'camera-on': 'camera', // FR-54
		'camera-off': 'camera-off',
		published: 'eye',
		practice: 'rotate-ccw',
		'time-left': 'timer', // FR-98
		'last-minute': 'timer'
	} as const;
	export type ChipStatus = keyof typeof MARKS;
	/** Every state, for the gallery. */
	export const CHIP_STATUSES = Object.keys(MARKS) as ChipStatus[];
</script>

<script lang="ts">
	// A state in the top bar or on a card. Not a control: it only shows a state, always with an icon and words (NFR-26).
	import Icon from './Icon.svelte';

	let { status, text }: { status: ChipStatus; text: string } = $props();
</script>

<span class="chip {status}" data-status={status}><Icon name={MARKS[status]} /><span>{text}</span></span>

<style>
	.chip {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		box-sizing: border-box;
		max-inline-size: 100%;
		min-block-size: 2rem;
		padding: var(--space-1) var(--space-3);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-pill);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--weight-strong) var(--text-sm) / var(--leading-tight) var(--font-body);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.chip :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.offline,
	.needs-internet {
		color: var(--c-offline);
		border-color: var(--c-offline);
	}
	:is(.backed-up, .ready-offline, .published) :global(.icon) {
		color: var(--c-right);
	}
	.waiting {
		color: var(--c-text-2);
		border-style: dashed;
	}
	/* FR-54: the camera-on mark stands out in the sun colour the whole time the camera is on. */
	.camera-on {
		border-color: var(--c-action-press);
		background: var(--c-action);
		color: var(--c-on-action);
	}
	/* The exam countdown: numbers that do not jump. The last minute keeps its words and adds a thick warm edge. */
	.time-left,
	.last-minute {
		font-size: var(--text-md);
		font-variant-numeric: tabular-nums;
	}
	.last-minute {
		border: 0.1875rem solid var(--c-miss);
		color: var(--c-miss);
	}
</style>
