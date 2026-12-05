<script lang="ts">
	// SCR-79 Lesson builder, order, note and due date (F-39; FR-83 to FR-86, FR-88): "Move up" and "Move down" set the
	// order with no dragging; a note of up to 500 characters and an optional due date; "Publish" or "Save as draft".
	// Once a student has a result the signs are locked, with the reason. Offline what was typed stays and publishing is
	// off, with the reason in words (FR-125). No character in a builder.
	import { dateWords, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import Field from '#lib/ui/Field.svelte';
	import Group from '#lib/ui/Group.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import type { LessonDetailsEvents, LessonDetailsState } from './LessonDetailsScreen.state.ts';

	// `state` is renamed: beside the $state rune, Svelte would read `$state` as a store of it.
	let { state: screen, onBack, onMove, onPublish, onSaveDraft, onSave, onUnpublish }: { state: LessonDetailsState } & LessonDetailsEvents =
		$props();

	// svelte-ignore state_referenced_locally
	let name = $state(screen.name);
	// svelte-ignore state_referenced_locally
	let note = $state(screen.note);
	// svelte-ignore state_referenced_locally
	let due = $state(screen.due);

	const published = $derived(screen.status === 'published');
	const offline = $derived(screen.status === 'offline');
	const locked = $derived(screen.results > 0);
	const typed = () => ({ name, note, due });
</script>

<AppFrame>
	{#snippet top()}
		<TopBar
			title={published ? screen.name : t('s73.newlesson')}
			exit={{ kind: 'back', label: t('btn.back'), onclick: onBack }}
			chips={published ? [{ status: 'published', text: t('s79b.pub') }] : offline ? [{ status: 'offline', text: t('chip.offline') }] : []}
		/>
	{/snippet}
	<FocusScreen>
		{#snippet head()}{#if !published}<p class="step">{t('s79.step')}</p>{/if}{/snippet}
		{#if offline}
			<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s79c.off')} />
			<p>{t('s79c.kept')}</p>
		{/if}
		<Instruction
			icon={published ? 'pencil' : offline ? 'wifi-off' : 'list-checks'}
			text={t(published ? 's79b.ins' : offline ? 's79c.ins' : 's79.ins')}
		/>
		<!-- 60 characters, as the mockup draws it; no requirement names a longest name (plan § Fields for AR-2). -->
		{#if !published}<Field label={t('s79.name')} kind="name" bind:value={name} maxlength={60} autocomplete="off" />{/if}
		<Group title={t('s79.order')} icon="list-checks" hint={published ? undefined : t('s79.orderhint')}>
			{#if locked}<InlineStatus icon="lock" tone="locked" status="locked" text={t('s79b.locked', { n: screen.results })} />{/if}
			<ol>
				{#each screen.signs as sign, i (sign.id)}
					<li>
						<span class="name">{sign.word}</span>
						{#if !locked}
							<Button kind="second" icon="arrow-up" iconOnly label={t('s79.up')} off={i === 0} onclick={() => onMove(i, -1)} />
							<Button kind="second" icon="arrow-down" iconOnly label={t('s79.down')} off={i === screen.signs.length - 1} onclick={() => onMove(i, 1)} />
						{/if}
					</li>
				{/each}
			</ol>
		</Group>
		<Field label={t('s79.note')} kind="long" bind:value={note} maxlength={500} hint={t('s79.count.n', { n: note.length })} />
		<Field label={t('s79.due')} kind="date" bind:value={due} words={dateWords(due)} hint={t('s79.duehint')} />
		{#if published}
			<!-- The note comes before Unpublish, which is quiet and only opens its confirm (OS-2, SCR-79d). -->
			<InlineStatus icon="info" text={t('s79b.unpubline')} />
			<ActionRow>
				<Button icon="check" label={t('s79b.save')} onclick={() => onSave(typed())} />
				<Button kind="quiet" icon="eye-off" label={t('s79b.unpub')} onclick={onUnpublish} />
			</ActionRow>
		{:else}
			<InlineStatus icon="sparkles" text={t('s79.what')} />
			<ActionRow>
				<Button icon="eye" label={t('s79.publish')} off={offline} onclick={() => onPublish(typed())} />
				<Button kind="second" icon="pencil" label={t('s79.draft')} off={offline} onclick={() => onSaveDraft(typed())} />
			</ActionRow>
		{/if}
	</FocusScreen>
</AppFrame>

<style>
	.step {
		margin: 0;
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	p {
		margin: 0;
	}
	ol {
		display: grid;
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		list-style: none;
	}
	li {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2);
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
	}
	.name {
		flex: 1;
		min-inline-size: 0;
		overflow-wrap: anywhere;
		font-weight: var(--weight-strong);
	}
</style>
