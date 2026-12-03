<script lang="ts">
	// SCR-03 Privacy notice at sign-up (F-04; FR-14, NFR-13, NFR-16, NFR-18, RA 10173): what is kept, what is never
	// kept, who sees it, how to delete it, and the under-18 line. The wording is a draft (Q-25). No character.
	// A signed-in user reopens it read-only from the Privacy notice row: the same notice, only Back (AF-33b).
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Note from '#lib/ui/Note.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import ErrorState from '#lib/ui/ErrorState.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { PrivacyNoticeEvents, PrivacyNoticeState } from './PrivacyNoticeScreen.state.ts';

	let { state, onBack, onAgree, onNotNow, onTryAgain, onGuest }: { state: PrivacyNoticeState } & PrivacyNoticeEvents =
		$props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={state.status === 'read' ? t('s38.privacy') : t('s03.title')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={state.status === 'offline' ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<CardScreen>
		{#if state.status === 'offline'}
			<Instruction icon="refresh-cw" text={t('s03.off.ins')} />
			<ErrorState icon="wifi-off" title={t('s03.off.title')} text={t('s03.off.more')}>
				<div class="row"><ActionRow>
					<Button icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
					<Button kind="second" label={t('s03.off.guest')} onclick={onGuest} />
				</ActionRow></div>
			</ErrorState>
		{:else if state.status === 'failed'}
			<Instruction icon="refresh-cw" text={t('s03.err.ins')} />
			<ErrorState title={t('s03.err.title')} text={t('s03.err.more')}>
				<div class="row"><ActionRow>
					<Button icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />
					<Button kind="quiet" label={t('btn.notnow')} onclick={onNotNow} />
				</ActionRow></div>
			</ErrorState>
		{:else}
			<Instruction icon="shield-check" text={t(state.status === 'read' ? 's03.read.ins' : 's03.ins')} />
			<Facts
				items={[
					{ icon: 'clipboard-list', head: t('s03.what.h'), text: t('s03.what') },
					{ icon: 'camera-off', head: t('s03.cam.h'), text: t('s03.cam') },
					{ icon: 'users', head: t('s03.who.h'), text: t('s03.who') },
					{ icon: 'trash', head: t('s03.del.h'), text: t('s03.del') }
				]}
			/>
			<Note kind="under18" text={t('s03.under18')} />
			<InlineStatus icon="shield-check" text={t('s03.law')} />
			<!-- Sticky: "I agree" stays in view while the notice scrolls, and the bar ends under the law line (AF-25). -->
			<ActionRow sticky>
				{#if state.status === 'read'}
					<Button icon="arrow-left" label={t('btn.back')} onclick={onBack} />
				{:else}
					<Button icon="check" label={t('s03.agree')} onclick={onAgree} />
					<Button kind="quiet" label={t('btn.notnow')} onclick={onNotNow} />
				{/if}
			</ActionRow>
		{/if}
	</CardScreen>
</AppFrame>

<style>
	/* The box's buttons fill the box, one per line on a phone; the guest button has no icon so its words fit (AF-25).
	   The box lays its buttons out in a flex row, so the row takes the whole line there. */
	.row {
		flex: 1 1 100%;
	}
</style>
