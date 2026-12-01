<script lang="ts">
	// Gallery entry of SignCard: the meaning closed; the meaning open with half speed on; a photo with no video tools.
	// Full width, so the card shows the video beside the words when it has room.
	import SignCard from './SignCard.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const howto = $derived([
		{ head: t('howto.shape'), text: t('reviewer.words') },
		{ head: t('howto.where'), text: t('reviewer.words') },
		{ head: t('howto.move'), text: t('reviewer.words') }
	]);
	const others = $derived([
		{ lang: t('meaning.other1'), text: t('s12b.other1') },
		{ lang: t('meaning.other2'), text: t('s12b.other2') }
	]);
	const mistake = $derived({ head: t('note.mistake'), text: t('reviewer.words') });
</script>

<div class="frames">
	<div class="cell">
		<SignCard
			signer={{ text: t('s12c.video') }}
			halfLabel={t('btn.half')}
			pauseLabel={t('btn.pause')}
			meaning={t('s12b.word')}
			moreLabel={t('meaning.more')}
			{others}
			{howto}
			{mistake}
			also={{ head: t('note.also'), text: t('reviewer.words') }}
		/>
		<small>the meaning closed, with "Also signed as"</small>
	</div>
	<div class="cell">
		<SignCard
			signer={{ text: t('s12b.video'), state: 'half' }}
			halfLabel={t('btn.half')}
			half
			pauseLabel={t('btn.pause')}
			meaning={t('s12b.word')}
			moreLabel={t('meaning.more')}
			{others}
			open
			{howto}
			{mistake}
		/>
		<small>the meaning open; half speed on</small>
	</div>
	<div class="cell">
		<SignCard
			signer={{ text: t('s12a.photo'), kind: 'photo' }}
			meaning={t('s12a.word')}
			moreLabel={t('meaning.more')}
			others={[
				{ lang: t('meaning.other1'), text: t('s12a.other1') },
				{ lang: t('meaning.other2'), text: t('s12a.other2') }
			]}
			{howto}
			{mistake}
		/>
		<small>a photo (a letter holds still): no video tools</small>
	</div>
</div>
