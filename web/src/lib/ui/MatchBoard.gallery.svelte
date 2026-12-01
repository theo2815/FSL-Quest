<script lang="ts">
	// Gallery entry of MatchBoard: a board at rest, and one with a right pair, a chosen sign and a pair that is not one.
	import MatchBoard from './MatchBoard.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="frames">
	<div class="cell">
		<MatchBoard
			signs={[{ text: t('match.s1') }, { text: t('match.s2') }, { text: t('match.s3') }]}
			meanings={[{ text: t('letter.b') }, { text: t('letter.a') }, { text: t('letter.c') }]}
		/>
		<small>rest</small>
	</div>
	<div class="cell">
		<MatchBoard
			signs={[
				{ text: t('match.s1'), state: 'right', mark: t('mark.right') },
				{ text: t('match.s2'), chosen: true, mark: t('mark.chosen') },
				{ text: t('match.s3'), state: 'miss', mark: t('mark.notpair') }
			]}
			meanings={[
				{ text: t('letter.a'), state: 'right', mark: t('mark.right') },
				{ text: t('letter.b') },
				{ text: t('letter.c'), state: 'miss', mark: t('mark.notpair') }
			]}
		/>
		<small>a right pair, a chosen sign, not a pair</small>
	</div>
</div>
