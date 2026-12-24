<script lang="ts">
	// Gallery entry of Note: every kind.
	import Note from './Note.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><Note text={t('s23.later')} /><small>plain</small></div>
	<div class="cell"><Note head={t('s22.hint.label')} text={t('s22.hint.slower')} /><small>plain, with a head</small></div>
	<div class="cell"><Note kind="mistake" head={t('note.mistake')} text={t('reviewer.words')} /><small>common mistake</small></div>
	<div class="cell"><Note kind="right" head={t('s21.word')} text={t('s21.line', { sign: 'A' })} /><small>right</small></div>
	<div class="cell"><Note kind="teacher" head={t('s54.note.h')} text={t('cl.note')} /><small>the teacher's note</small></div>
	<div class="cell"><Note kind="private" text={t('s92.remind')} /><small>the personal-data reminder</small></div>
	<div class="cell"><Note kind="under18" text={t('s03.under18')} /><small>the under-18 line</small></div>
</div>
