<script lang="ts">
	// SCR-39 Account (F-07, F-04; FR-06, FR-09, FR-11, FR-125): change the name shown on certificates and class lists,
	// log out, delete the account; each step opens its confirm. Offline, the name and delete are off and say why.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Group from '#lib/ui/Group.svelte';
	import Field from '#lib/ui/Field.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import type { AccountEvents, AccountState } from './AccountScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let {
		state: screen,
		onBack,
		onSaveName,
		onLogOut,
		onPrivacy,
		onDelete,
		onHome,
		onPractice,
		onProgress,
		onSettings
	}: { state: AccountState } & AccountEvents = $props();

	// The typed name starts from the state; the screen keeps what the user types until Save hands it out.
	// svelte-ignore state_referenced_locally
	let first = $state(screen.first);
	// svelte-ignore state_referenced_locally
	let last = $state(screen.last);
	let tried = $state(false);
	const empty = $derived(!first.trim());
	const need = $derived(screen.offline ? t('s39e.need') : undefined);

	function save() {
		tried = true;
		if (!empty) onSaveName({ first: first.trim(), last: last.trim() });
	}
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t('s38.account')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={[
				screen.offline
					? // One chip offline: the "Offline" label (FR-125) carries the backup state too (FR-126), not two that say nearly the same.
						{ status: 'offline' as const, text: t(screen.backup === 'waiting' ? 's39e.waiting' : 's39e.saved') }
					: { status: screen.backup, text: t(screen.backup === 'waiting' ? 'chip.waiting' : 'chip.backedup') }
			]}
		/>
	{/snippet}
	{#snippet nav()}
		<NavTabs
			label={t('nav.label')}
			tabs={[
				{ label: t('nav.home'), icon: 'house', onselect: onHome },
				{ label: t('nav.practice'), icon: 'rotate-ccw', onselect: onPractice },
				{ label: t('nav.progress'), icon: 'trophy', onselect: onProgress },
				{ label: t('nav.settings'), icon: 'settings', current: true, onselect: onSettings }
			]}
		/>
	{/snippet}
	<div class="column">
		{#if screen.offline}<Instruction icon="wifi-off" text={t('s39e.ins')} />{/if}
		<Group title={t('s39.name')} icon="pencil" hint={t('s04.why')}>
			{#if !screen.offline}<Instruction icon="pencil" text={t('s39.ins')} />{/if}
			<Field
				label={t('s04.first')}
				bind:value={first}
				autocomplete="given-name"
				error={empty ? t('s04.err') : undefined}
				left={tried}
				off={need}
			/>
			<Field label={t('s04.last')} bind:value={last} autocomplete="family-name" off={need} />
			{#if !screen.offline}
				<ActionRow><Button kind="second" icon="check" label={t('s39.save')} onclick={save} /></ActionRow>
			{/if}
		</Group>
		<Group title={t('s39.signin')} icon="user">
			<ActionRow><Button kind="second" icon="log-out" label={t('s39.logout')} onclick={onLogOut} /></ActionRow>
			<ListRow icon="shield-check" title={t('s38.privacy')} text={t('s38.privacy.text')} onopen={onPrivacy} />
		</Group>
		<!-- Delete has its own row at the bottom, never level with Log out; the line repeats what its confirm deletes. -->
		<div class="delete">
			<ActionRow><Button kind="warn" icon="trash" label={t('s39.delete')} off={screen.offline} onclick={onDelete} /></ActionRow>
			{#if screen.offline}<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={need ?? ''} />{/if}
			<p>{t('s39d.gone')}</p>
		</div>
	</div>
</AppFrame>

<style>
	/* One column, held to a reading width on a laptop, as Settings. */
	.column {
		display: grid;
		gap: var(--space-4);
		inline-size: 100%;
		max-inline-size: 40em;
	}
	.delete {
		display: grid;
		gap: var(--space-2);
		margin-block-start: var(--space-4);
	}
	p {
		margin: 0;
	}
</style>
