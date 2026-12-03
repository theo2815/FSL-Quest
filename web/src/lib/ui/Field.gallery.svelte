<script lang="ts">
	// Gallery entry of Field: every kind (a name is one line, AF-10), and rest, focus, error (after the user left the
	// field) and off with its reason. A date says its value in words under it (AF-16).
	// The first field holds an error that waits: tab out of it to see it (tests/gallery.spec.ts checks this).
	import Field from './Field.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Field label={t('s72.label')} hint={t('s72.hint')} error={t('s72b.err')} maxlength={60} />
		<small>rest: the error waits until you leave the field</small>
	</div>
	<div class="cell">
		<Field label={t('s04.first')} value="Ana" autocomplete="given-name" look="focus" />
		<small>focus</small>
	</div>
	<div class="cell">
		<Field label={t('s04.first')} error={t('s04.err')} left />
		<small>error, after the user left the field</small>
	</div>
	<div class="cell">
		<Field label={t('s78.search')} kind="search" hint={t('s78.hint')} />
		<small>search</small>
	</div>
	<div class="cell">
		<Field label={t('s83.limit')} kind="number" value="20" min={1} max={180} hint={t('s83.limithint')} />
		<small>number</small>
	</div>
	<div class="cell">
		<Field
			label={t('s79.due')}
			kind="date"
			value="2026-12-05"
			words={t('date.words', { wd: t('date.wd6'), m: t('date.m12'), d: 5 })}
			hint={t('s79.duehint')}
		/>
		<small>date, in words under it</small>
	</div>
	<div class="cell">
		<Field label={t('s83.time')} kind="time" value="09:00" />
		<small>time</small>
	</div>
	<div class="cell">
		<Field label={t('s79.note')} kind="long" value={t('cl.note')} maxlength={500} hint={t('s79.count')} />
		<small>long text with a count</small>
	</div>
	<div class="cell">
		<Field label={t('s79.name')} kind="name" value="Greetings" maxlength={60} />
		<small>name: one line, never a line break</small>
	</div>
	<div class="cell">
		<Field label={t('s79.name')} kind="name" value="Greeting, thanks and goodbyes for our Grade 9 Narra FSL Club" maxlength={60} />
		<small>name, 60 characters: wraps, never hidden</small>
	</div>
	<div class="cell">
		<Field label={t('s50.label')} kind="code" hint={t('s50.hint')} />
		<small>the class code</small>
	</div>
	<div class="cell">
		<Field label={t('s50.label')} kind="code" value="K7P2QX" error={t('s50b.err')} left />
		<small>the class code, error</small>
	</div>
	<div class="cell">
		<Field label={t('s50.label')} kind="code" off={t('s50e.ins')} />
		<small>off, with its reason</small>
	</div>
</div>
