<script lang="ts">
	// Gallery entry of SignerBox: video, photo, demo; half speed on; loading; missing offline; small.
	import SignerBox from './SignerBox.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><SignerBox text={t('signer.video')} /><small>video</small></div>
	<div class="cell"><SignerBox kind="photo" text={t('signer.photo')} /><small>photo</small></div>
	<div class="cell"><SignerBox kind="photo" photoSrc="media/alphabet/a.webp" text={t('signer.photo')} /><small>photo (real)</small></div>
	<div class="cell"><SignerBox kind="demo" text={t('signer.demo')} /><small>demo</small></div>
	<div class="cell"><SignerBox state="half" text={t('signer.half')} /><small>half speed on</small></div>
	<div class="cell"><SignerBox state="loading" text={t('signer.loading')} /><small>loading</small></div>
	<div class="cell"><SignerBox state="missing" text={t('signer.missing')} /><small>missing offline: says what to do</small></div>
	<div class="cell">
		<SignerBox state="missing" text={t('signer.missing')} retryLabel={t('btn.tryagain')} /><small>missing offline, with Try again</small>
	</div>
	<div class="cell"><SignerBox small kind="photo" text={t('match.s1')} /><small>small (in a Match option)</small></div>
	<div class="cell"><SignerBox small kind="photo" photoSrc="media/alphabet/a.webp" text={t('match.s1')} /><small>small photo (in a Match option)</small></div>
</div>
