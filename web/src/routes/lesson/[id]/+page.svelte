<script lang="ts">
	// Placeholder until S2-10 shows the lesson.
	import { page } from '$app/state';
	import { t } from '#lib/data/text.svelte.ts';
</script>

<h1>{t('brand')}</h1>
<p>{page.params.id}</p>
