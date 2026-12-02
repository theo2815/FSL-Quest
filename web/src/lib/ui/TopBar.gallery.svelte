<script lang="ts">
	// Gallery entry of TopBar, each with a long title: the title alone; back and 2 chips; close and the lesson parts;
	// the exam countdown and its bar; the last minute.
	import TopBar from './TopBar.svelte';
	import StepParts from './StepParts.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
	const parts = $derived([
		{ label: t('part.learn'), icon: 'book-open' },
		{ label: t('part.quiz'), icon: 'list-checks' },
		{ label: t('part.check'), icon: 'camera' }
	]);
</script>

<div class="frames">
	<div class="cell"><div class="shot"><TopBar title={t('s08.title')} /></div><small>a title</small></div>
	<div class="cell">
		<div class="shot">
			<TopBar
				title={t('s08.title')}
				exit={{ kind: 'back', label: t('btn.back') }}
				chips={[
					{ status: 'offline', text: t('chip.offline') },
					{ status: 'waiting', text: t('chip.waiting') }
				]}
			/>
		</div>
		<small>back and 2 chips</small>
	</div>
	<div class="cell">
		<div class="shot">
			<TopBar title={t('s08.title')} exit={{ kind: 'close', label: t('lesson.close') }}>
				<StepParts label={t('lesson.parts')} {parts} now={1} done={t('mark.completed')} />
			</TopBar>
		</div>
		<small>close and the lesson parts</small>
	</div>
	<div class="cell">
		<div class="shot">
			<TopBar
				title={t('s08.title')}
				chips={[{ status: 'time-left', text: t('s56.time', { time: '12:40' }) }]}
				time={{ value: 760, max: 1200, label: t('s56.timebar') }}
			/>
		</div>
		<small>the exam countdown</small>
	</div>
	<div class="cell">
		<div class="shot">
			<TopBar
				title={t('s08.title')}
				chips={[{ status: 'last-minute', text: t('s56.time', { time: '0:40' }) }]}
				time={{ value: 40, max: 1200, label: t('s56.timebar') }}
			/>
		</div>
		<small>the last minute</small>
	</div>
</div>
