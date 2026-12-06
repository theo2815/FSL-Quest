<script lang="ts">
	// SCR-38 Settings (F-02; FR-17, FR-18) and SCR-70, the teacher mode switch (F-34; FR-12, FR-13). The setting is
	// "Text language" and says the signs stay FSL. Teacher mode needs no approval; a guest sees why it is off. One
	// column, held to a reading width on a laptop.
	import { LANGS, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import NavTabs from '#lib/ui/NavTabs.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Group from '#lib/ui/Group.svelte';
	import ChoiceRow from '#lib/ui/ChoiceRow.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Switch from '#lib/ui/Switch.svelte';
	import ListRow from '#lib/ui/ListRow.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { SettingsEvents, SettingsState } from './SettingsScreen.state.ts';

	let {
		state,
		onLang,
		onTeacher,
		onAccount,
		onLogin,
		onPrivacy,
		onCreateClass,
		onNotNow,
		onHome,
		onPractice,
		onProgress
	}: { state: SettingsState } & SettingsEvents = $props();

	const BACKUP = { 'on-phone': 'chip.onphone', 'backed-up': 'chip.backedup', waiting: 'chip.waiting' } as const;
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={t('nav.settings')}
			chips={[
				...(state.offline ? [{ status: 'offline' as const, text: t('chip.offline') }] : []),
				{ status: state.backup, text: t(BACKUP[state.backup]) }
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
				{ label: t('nav.settings'), icon: 'settings', current: true }
			]}
		/>
	{/snippet}
	<div class="column">
		<Instruction icon="settings" text={t('s38.ins')} />
		<Group fieldset title={t('s38.lang')} icon="languages" hint={t('s38.keep')}>
			{#each LANGS as lang (lang)}
				<ChoiceRow label={t(`lang.${lang}`)} name="lang" chosen={state.lang === lang} onchange={() => onLang(lang)} />
			{/each}
			<InlineStatus icon="info" status="fsl" text={t('s38.fsl')} />
		</Group>
		<Group title={t('s38.teach')} icon="graduation-cap">
			<Switch
				label={t('s38.teacher')}
				text={t('s38.teacher.text')}
				on={state.teacher}
				onWord={t('mark.on')}
				offWord={t('mark.off')}
				off={state.name ? undefined : t('s38.needacc')}
				onchange={onTeacher}
			/>
			{#if state.tip}
				<div class="tip">
					<Mascot pose="look" line={t('s70.bubble')} />
					<Instruction icon="plus" text={t('s70.ins')} />
					<p>{t('s70.both')}</p>
					<ActionRow>
						<Button kind="go" icon="plus" label={t('s70.create')} onclick={onCreateClass} />
						<Button kind="quiet" label={t('btn.notnow')} onclick={onNotNow} />
					</ActionRow>
				</div>
			{/if}
		</Group>
		<Group title={t('s38.account')} icon="user" hint={state.name ? undefined : t('s38b.why')}>
			{#if state.name}
				<ListRow icon="user" title={state.name} text={t('s38.account.text')} onopen={onAccount} />
			{:else}
				<InlineStatus icon="smartphone" status="on-phone" text={t('s02.guestnote')} />
			{/if}
			<ListRow icon="shield-check" title={t('s38.privacy')} text={t('s38.privacy.text')} onopen={onPrivacy} />
		</Group>
		{#if !state.name && onLogin}
			<ActionRow><Button kind="second" icon="log-in" label={t('btn.login')} onclick={onLogin} /></ActionRow>
		{/if}
	</div>
</AppFrame>

<style>
	/* One column, held to a reading width on a laptop. */
	.column {
		display: grid;
		gap: var(--space-4);
		inline-size: 100%;
		max-inline-size: 40em;
	}
	.tip {
		display: grid;
		gap: var(--space-3);
		margin-block-start: var(--space-3);
	}
	p {
		margin: 0;
	}
</style>
