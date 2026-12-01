<script lang="ts">
	// Gallery entry of CameraFrame: getting ready, ready, signing, can't see your hands, camera off. Each in a
	// CameraStep, as on a screen, so "Skip for now" sits under every frame.
	import CameraFrame from './CameraFrame.svelte';
	import CameraStep from './CameraStep.svelte';
	import HoldRing from './HoldRing.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<CameraStep label={t('btn.skip')}><CameraFrame state="getting-ready" text={t('s18a.title')} camera={t('cam.on')} /></CameraStep>
		<small>getting ready</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="ready" text={t('cam.guide')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} />
		</CameraStep>
		<small>ready: the guide box, mirror view, try 1 of 3</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })}>
				<HoldRing used={1 / 3} text={t('s20.time', { s: 2 })} />
			</CameraFrame>
		</CameraStep>
		<small>signing: the hold ring</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="no-hands" text={t('s20b.alert')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.notry')} />
		</CameraStep>
		<small>can't see your hands: no try used</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')} note={t('s30.note')}><CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} /></CameraStep>
		<small>camera off, with the Final Quest note</small>
	</div>
</div>
