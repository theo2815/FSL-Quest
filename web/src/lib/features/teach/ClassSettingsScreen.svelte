<script lang="ts">
	// SCR-91 Class settings, the leaderboard switch (F-47, F-29; FR-106, FR-107): it starts on, and says its state in
	// words. While on, "Open leaderboard" shows the teacher the students' SCR-59; off, it is hidden for every student, and
	// the screen says so. The join code tools are SCR-74.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import SubNav from '#lib/ui/SubNav.svelte';
	import Group from '#lib/ui/Group.svelte';
	import Switch from '#lib/ui/Switch.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import { sections, tabs } from './main.ts';
	import type { ClassSettingsEvents, ClassSettingsState } from './ClassSettingsScreen.state.ts';

	let {
		state,
		onBack,
		onLeaderboard,
		onOpenLeaderboard,
		onCodeTools,
		onWork,
		onStudents,
		onResults,
		onPractice,
		onProgress,
		onSettings
	}: { state: ClassSettingsState } & ClassSettingsEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={state.className} exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }} chips={[{ status: 'backed-up', text: t('chip.backedup') }]} />
	{/snippet}
	{#snippet nav()}
		<NavTabs label={t('nav.label')} tabs={tabs({ onPractice, onProgress, onSettings })} />
	{/snippet}
	<SubNav label={t('s53.sections')} links={sections('settings', { onWork, onStudents, onResults })}>
		<Instruction icon="settings" text={t('s91.ins')} />
		<Group title={t('s91.group')} icon="trophy">
			<Switch label={t('s91.board')} text={t('s91.board.text')} on={state.leaderboard} onWord={t('mark.on')} offWord={t('mark.off')} onchange={onLeaderboard} />
			{#if state.leaderboard}
				<!-- In an ActionRow, so on a laptop it stops at the row's width, never a banner across the card (audit L1110). -->
				<ActionRow><Button kind="second" icon="trophy" label={t('s91.openboard')} onclick={onOpenLeaderboard} /></ActionRow>
			{:else}
				<InlineStatus icon="eye-off" status="hidden" text={t('s91b.hidden')} />
			{/if}
		</Group>
		<Group title={t('s91.code')} icon="key-round">
			<ActionRow><Button kind="second" icon="key-round" label={t('s73.tools')} onclick={onCodeTools} /></ActionRow>
		</Group>
	</SubNav>
</AppFrame>
