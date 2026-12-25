<script lang="ts">
	// Gallery entry of CameraFrame: getting ready, ready, hands seen, picture layer, signing, can't see your hands, camera off,
	// then the live states (LH-6): bubbles left and right, the ring empty, half and full, over a light and a dark backdrop.
	// Each in a CameraStep, as on a screen, so "Skip for now" sits under every frame. ui may not import signcheck, so the
	// ring here is a still stand-in at a fixed fill; the real one is signcheck's HoldRing. The live words are stand-ins
	// until the signing screen's own words land (LH-7).
	import CameraFrame from './CameraFrame.svelte';
	import CameraStep from './CameraStep.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

{#snippet light()}<span class="backdrop light"></span>{/snippet}
{#snippet dark()}<span class="backdrop dark"></span>{/snippet}
{#snippet ringAt(fill: number)}
	<svg class="ring-sample" viewBox="0 0 24 24" style:--fill={fill}><circle cx="12" cy="12" r="9" pathLength="1" /><circle class="on" cx="12" cy="12" r="9" pathLength="1" /></svg>
{/snippet}
{#snippet empty()}{@render ringAt(0)}{/snippet}
{#snippet half()}{@render ringAt(0.5)}{/snippet}
{#snippet full()}{@render ringAt(1)}{/snippet}

<div class="states">
	<div class="cell">
		<CameraStep label={t('btn.skip')}><CameraFrame state="getting-ready" text={t('s18a.title')} camera={t('cam.on')} /></CameraStep>
		<small>getting ready</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}><CameraFrame state="getting-ready" text={t('s18a.title')} camera={t('cam.off')} cameraOff /></CameraStep>
		<small>getting ready, the camera not open yet</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="ready" text={t('cam.guide')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} />
		</CameraStep>
		<small>ready: the words in the strip, mirror view, try 1 of 3</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="hands-seen" text={t('cam.handsSeen')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} />
		</CameraStep>
		<small>hands seen: before a try is used</small>
	</div>
	<div class="cell">
		{#snippet picture()}<span data-plain-picture>F</span>{/snippet}
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="ready" text={t('cam.guide')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} {picture} />
		</CameraStep>
		<small>ready with a plain element as the picture: mirrored behind the strip</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} />
		</CameraStep>
		<small>signing: the sign asked for, no clock</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="no-hands" text={t('s20b.alert.nohand')} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.notry')} />
		</CameraStep>
		<small>can't see your hands: no try used</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')} note={t('s30.note')}><CameraFrame state="off" text={t('s16.f3')} camera={t('cam.off')} /></CameraStep>
		<small>camera off, with the Final Quest note</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={light} ring={empty} say="" />
		</CameraStep>
		<small>live, not matching: light backdrop, ring empty, no bubble</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={light} ring={half} bubble={{ words: t('cam.handsSeen'), tone: 'hold', corner: 'left' }} say={t('cam.handsSeen')} />
		</CameraStep>
		<small>live, matching: light backdrop, hold bubble left, ring half</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={dark} ring={full} bubble={{ words: t('cam.handsSeen'), tone: 'hold', corner: 'right' }} say={t('cam.handsSeen')} />
		</CameraStep>
		<small>live, matching: dark backdrop, hold bubble right, ring full</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={dark} ring={empty} bubble={{ words: t('s20b.alert.partlyout'), tone: 'cant-see', corner: 'left' }} say={t('s20b.alert.partlyout')} />
		</CameraStep>
		<small>live, can't see: dark backdrop, bubble left, ring empty</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={dark} ring={empty} bubble={{ words: t('cam.dark'), tone: 'dark', corner: 'left' }} say={t('cam.dark')} />
		</CameraStep>
		<small>a dark room: the message over the whole width, above the middle</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<CameraFrame state="signing" text={t('s20.now', { sign: 'A' })} camera={t('cam.on')} mirror={t('cam.mirror')} tries={t('cam.try1', { n: 1, total: 3 })} picture={light} ring={full} bubble={{ words: t('s13.bubble.right'), tone: 'nice', corner: 'right' }} say={t('s13.bubble.right')} />
		</CameraStep>
		<small>live, nice: light backdrop, bubble right, ring full</small>
	</div>
</div>

<style>
	/* Plain backdrops in place of a camera picture, the brightest and the darkest, so contrast can be judged. */
	.backdrop {
		display: block;
		block-size: 100%;
	}
	.backdrop.light {
		background: var(--c-surface);
	}
	.backdrop.dark {
		background: var(--c-text);
	}
	.ring-sample {
		inline-size: 1.5em;
		block-size: 1.5em;
		rotate: -90deg;
	}
	.ring-sample circle {
		fill: none;
		stroke: var(--c-on-primary);
		stroke-opacity: 0.35;
		stroke-width: 3.5;
	}
	.ring-sample .on {
		stroke: var(--c-right-fill);
		stroke-opacity: 1;
		stroke-dasharray: 1;
		stroke-dashoffset: calc(1 - var(--fill));
	}
	[data-plain-picture] {
		display: grid;
		place-items: center;
		block-size: 100%;
		font-size: 5rem;
		font-weight: var(--weight-strong);
		opacity: 0.45;
	}
</style>
