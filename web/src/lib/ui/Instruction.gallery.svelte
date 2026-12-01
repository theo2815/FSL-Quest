<script lang="ts">
	// Gallery entry of Instruction: an icon and a line of 12 words or fewer. It has one state.
	import Instruction from './Instruction.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><Instruction icon="play" text={t('s35b.ins')} /><small>rest</small></div>
	<div class="cell"><Instruction icon="refresh-cw" text={t('s22.ins')} /><small>rest</small></div>
	<div class="cell"><Instruction icon="download" text={t('s92.ins')} /><small>rest</small></div>
</div>
