<script lang="ts">
	// Gallery entry of Mascot (CH-11B): every body still, a portrait for each of the eight moods beside its line
	// (Hello with its Blink, Hooray and Wait move once), and small. Hidden: the gallery's "Character off" link.
	// The completion crossing plays on SCR-24 (CH-11F); here, a revisit after it, with Bao on the next island.
	import catalog from '#shared/animations/bao/catalog.json';
	import Mascot from './Mascot.svelte';
	import Button from './Button.svelte';
	import Instruction from './Instruction.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();

	const bodies = Object.keys(catalog.assets.bodies) as (keyof typeof catalog.assets.bodies)[];
	// One use per mood (every face but Blink), with the line of its first UI state.
	const moods = ['welcome', 'check-passed', 'check-retry', 'checker-loading', 'quest-ready', 'quest-passed', 'empty-progress', 'new-badge'] as const;
	const lineOf = (use: (typeof moods)[number]) => t(Object.values(catalog.uses[use].states)[0]);
	let played = $state(0);
</script>

<div class="states">
	{#each bodies as body (body)}
		<div class="cell"><Mascot pose={body} /><small>{body}</small></div>
	{/each}
</div>
<div class="states">
	{#key played}
		{#each moods as use (use)}
			<div class="cell"><Mascot {use} line={lineOf(use)} /><small>{use}: {catalog.uses[use].face}</small></div>
		{/each}
	{/key}
	<div class="cell"><Mascot pose="hooray" line={t('s21.bubble')} small /><small>small</small></div>
</div>
<!-- Small beside a taller bubble: the tail stays level with Bao, not above his head (AF-18). -->
<div class="frames">
	<div class="cell">
		<div class="shot">
			<Mascot use="next-step" small line={t('s87b.bubble')} />
		</div>
		<small>small, beside a longer line</small>
	</div>
</div>
<div class="states">
	<div class="cell">
		<Mascot
			use="lesson-completed"
			line={t('bao.lesson.completed')}
			crossing={{
				arrival: t('bao.lesson.arrival', { island: t('bao.lesson.island', { n: 2 }), topic: t('bao.lesson.topic.l2') }),
				skip: t('bao.lesson.skip'),
				arrived: true
			}}
		/>
		<small>lesson-arrival: a revisit</small>
	</div>
</div>
<!-- The words and the action beside the character stay when it is hidden (NFR-23). The button plays the moves again. -->
<Instruction icon="play" text={t('s35b.ins')} />
<Button label={t('btn.tryagain')} kind="second" icon="play" onclick={() => played++} />
