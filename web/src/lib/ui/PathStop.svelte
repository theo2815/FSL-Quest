<script lang="ts">
	// A stop on the quest map (FR-24) as its island (IM-9): a lesson's island in its course's route order (D17-3), or
	// the shared Challenge or Final Quest island (D18-1). Your next lesson island flies the flag; a completed or mastered
	// one grows a swaying palm. The look, the marks and the motion are Island's; a locked island stays a button, so it
	// is found in order, and says what opens it.
	import type { Snippet } from 'svelte';
	import Island from './Island.svelte';
	import { islandArt } from './map.ts';

	type Props = {
		/** One of the 5 marks of FR-24, as Island names them (ESLint cannot read a type out of a .svelte file). */
		status: 'locked' | 'not-started' | 'in-progress' | 'completed' | 'mastered';
		/** The mark's words: "Locked", "In progress". */
		word: string;
		/** The step: "Lesson 1 · A to E". */
		name: string;
		/** The course's folder in the map set: "fsl-alphabet". */
		course: string;
		/** A lesson's number in its course (1 = the first), or the Challenge or the Final Quest. */
		step: number | 'challenge' | 'final-quest';
		/** On a locked stop: what opens it. */
		opens?: string;
		/** The words "Next": this is your next stop. */
		next?: string;
		/** "Needs internet once": the step is not on this device yet. */
		needsInternet?: string;
		/** Bao with his line, on the island (the screen picks his use). */
		guide?: Snippet;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onopen?: () => void;
	};
	let { status, word, name, course, step, opens, next, needsInternet, guide, look, onopen }: Props = $props();

	const art = $derived(typeof step === 'number' ? islandArt(course, step) : `${step}.svg`);
	// The Challenge and Final Quest islands carry their own flag (IM-7).
	const prop = $derived(
		next && typeof step === 'number' ? 'flag' : status === 'completed' || status === 'mastered' ? 'palm' : undefined
	);
</script>

<Island {status} {word} {name} {art} {opens} {next} {needsInternet} {prop} {guide} {look} {onopen} />
