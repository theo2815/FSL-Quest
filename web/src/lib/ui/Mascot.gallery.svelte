<script lang="ts">
	// Gallery entry of Mascot: a pose with a line, a pose alone, small. Hidden: the gallery's "Character off" link.
	import Mascot from './Mascot.svelte';
	import Instruction from './Instruction.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><Mascot pose="look" line={t('s10.bubble')} /><small>a pose and a line</small></div>
	<div class="cell"><Mascot pose="rest" /><small>a pose alone</small></div>
	<div class="cell"><Mascot pose="hooray" line={t('s21.bubble')} small /><small>small</small></div>
</div>
<!-- The words beside the character carry the instruction, so they stay when it is hidden (NFR-23). -->
<Instruction icon="play" text={t('s35b.ins')} />
