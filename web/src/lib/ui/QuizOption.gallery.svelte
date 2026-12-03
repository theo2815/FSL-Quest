<script lang="ts">
	// Gallery entry of QuizOption: rest, hover, focus, pressed, chosen, right, miss, the answer, off, and a letter answer.
	import QuizOption from './QuizOption.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
</script>

<div class="states">
	<div class="cell"><QuizOption letter={t('letter.a')} label={t('s12b.word')} /><small>rest</small></div>
	{#each looks as look (look)}
		<div class="cell"><QuizOption letter={t('letter.a')} label={t('s12b.word')} {look} /><small>{look}</small></div>
	{/each}
	<div class="cell"><QuizOption letter={t('letter.a')} label={t('s12b.word')} chosen mark={t('mark.chosen')} /><small>chosen (Match: the first tap)</small></div>
	<div class="cell"><QuizOption letter={t('letter.a')} label={t('s12b.word')} state="right" mark={t('mark.right')} /><small>right</small></div>
	<div class="cell"><QuizOption letter={t('letter.b')} label={t('s12a.word')} state="miss" mark={t('mark.notthis')} /><small>miss: warm, a cross, words</small></div>
	<div class="cell"><QuizOption letter={t('letter.a')} label={t('s12b.word')} state="answer" mark={t('mark.answer')} /><small>the answer, after a miss</small></div>
	<div class="cell"><QuizOption letter={t('letter.c')} label={t('s12a.word')} state="off" /><small>off: after the answer</small></div>
	<div class="cell"><QuizOption label={t('letter.a')} /><small>a letter answer (Watch & Pick, Match): centred, big</small></div>
	<div class="cell"><QuizOption label={t('letter.b')} state="right" mark={t('mark.right')} /><small>a letter answer: right</small></div>
	<div class="cell"><QuizOption label={t('letter.d')} state="miss" mark={t('mark.notthis')} /><small>a letter answer: miss</small></div>
</div>
