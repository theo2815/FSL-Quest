<script lang="ts">
	// SCR-12 Learn (F-10; FR-19, FR-27, FR-53, FR-125, FR-132): one sign card. The video sits above the words on a phone
	// and beside them on a laptop; the character is beside the card, never on the video. The words show at once while
	// the video loads, and a video missing offline says what to do while the lesson goes on.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import FocusScreen from '#lib/ui/FocusScreen.svelte';
	import ProgressBar from '#lib/ui/ProgressBar.svelte';
	import SignCard from '#lib/ui/SignCard.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { LearnEvents, LearnState } from './LearnScreen.state.ts';

	let { state, onClose, onNext, onBack, onHalf, onPause, onTryAgain }: { state: LearnState } & LearnEvents = $props();

	const sign = $derived(state.sign);
	// Until the FSL reviewer's words exist, every how-to line holds their placeholder.
	const reviewer = $derived(t('reviewer.words'));
	const signer = $derived(
		state.media === 'loading'
			? { text: t('signer.loading'), state: 'loading' as const }
			: state.media === 'missing'
				? { text: t('signer.missing'), state: 'missing' as const, retryLabel: t('btn.tryagain'), onretry: onTryAgain }
				: { text: t(sign.box), kind: sign.photo ? ('photo' as const) : ('video' as const), state: state.half ? ('half' as const) : ('rest' as const) }
	);
	// No video tools for a photo, nor while there is no video to play.
	const tools = $derived(!sign.photo && !state.media);
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<FocusScreen wide>
		{#snippet head()}
			<ProgressBar value={state.count.n} max={state.count.total} text={t('s12a.count', state.count)} />
		{/snippet}
		<SignCard
			{signer}
			halfLabel={tools ? t('btn.half') : undefined}
			half={state.half}
			pauseLabel={tools ? t('btn.pause') : undefined}
			meaning={t(sign.word)}
			moreLabel={t('meaning.more')}
			others={[
				{ lang: t('meaning.other1'), text: t(sign.others[0]) },
				{ lang: t('meaning.other2'), text: t(sign.others[1]) }
			]}
			open={state.open}
			howto={[
				{ head: t('howto.shape'), text: reviewer },
				{ head: t('howto.where'), text: reviewer },
				{ head: t('howto.move'), text: reviewer }
			]}
			mistake={{ head: t('note.mistake'), text: reviewer }}
			also={sign.also ? { head: t('note.also'), text: reviewer } : undefined}
			onhalf={onHalf}
			onpause={onPause}
		/>
		{#if state.resumed}
			<Mascot use="lesson-resume" line={t('bao.lesson.resume')} />
		{:else if state.count.n === 1}
			<!-- Bao adds a feeling; the instruction line under it says what to do (audit L555). -->
			<Mascot pose="look" line={t('bao.lesson.learn')} />
		{/if}
		{#if state.media === 'missing'}
			<Instruction icon="wifi-off" text={t('s12d.ins')} />
		{:else}
			<Instruction icon="eye" text={t('s12.ins')} />
		{/if}
		<ActionRow sticky>
			<Button kind="go" icon="arrow-right" label={t('btn.next')} onclick={onNext} />
			{#if state.count.n > 1}<Button kind="second" icon="arrow-left" label={t('btn.back')} onclick={onBack} />{/if}
		</ActionRow>
	</FocusScreen>
</AppFrame>
