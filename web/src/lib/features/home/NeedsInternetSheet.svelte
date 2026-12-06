<script lang="ts">
	// SCR-40 Needs internet (F-22; FR-120, FR-125): two lines only, what needs internet (the title) and that the lessons
	// still work. Its host screen opens it; "OK, got it" is the safe choice and has the focus.
	import { t } from '#lib/data/text.svelte.ts';
	import Sheet from '#lib/ui/Sheet.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { NeedsInternetEvents, NeedsInternetState } from './NeedsInternetSheet.state.ts';

	let { state, onOk }: { state: NeedsInternetState } & NeedsInternetEvents = $props();
	const TITLE = { login: 's40.title', lesson: 's40.title.lesson', install: 's40.title.install' } as const;
</script>

<Sheet open title={t(TITLE[state.what])} onclose={onOk}>
	<Mascot use="offline" line={t('s40.bubble')} />
	<Instruction icon="wifi-off" text={t('s40.more')} />
	{#snippet actions()}
		<Button kind="second" label={t('btn.ok')} autofocus onclick={onOk} />
	{/snippet}
</Sheet>
