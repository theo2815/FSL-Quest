<script lang="ts">
	// The tracked hand as a skeleton (LH-5, F-469, F-474; FR-50): 21 dots and the finger lines over the camera picture,
	// white while not matching and green while the hand matches the asked sign, each with a thin dark edge so it shows on
	// a bright picture too (NFR-24). A feature hands it into CameraFrame's `picture` snippet beside Preview, so the frame's
	// picture layer mirrors it, clips it and hides it from screen readers; the recorder never mounts it (FR-129).
	// Points never enter reactive state and the canvas is never read back, saved or sent (FR-42): one plain value, drawn
	// on the next animation frame, never inside the eyes callback (F-464, F-466). It does not animate; the glow is CSS.
	// For a moving sign it draws the way its fingertip just came, under the hand: older parts are thinner (SC-MOVE-1).
	import { coverPoint } from './cover.ts';
	import type { LiveFeed } from './signchecker.ts';
	import { createSteady, type DrawnHand } from './steady.ts';

	let { feed }: { feed: LiveFeed | null } = $props();
	let canvas: HTMLCanvasElement | undefined = $state();
	let matching = $state(false);

	// The finger lines: the palm, then each finger from its base out (the tracker's 21-point hand).
	const BONES = [
		[0, 1], [1, 2], [2, 3], [3, 4],
		[0, 5], [5, 6], [6, 7], [7, 8],
		[5, 9], [9, 10], [10, 11], [11, 12],
		[9, 13], [13, 14], [14, 15], [15, 16],
		[13, 17], [0, 17], [17, 18], [18, 19], [19, 20]
	] as const;

	// As in HoldRing: the same feed handed in again with a new cue must not run the clean-up below, which wipes the hand.
	const live = $derived(feed);

	$effect(() => {
		const el = canvas;
		const ctx = el?.getContext('2d');
		if (!el || !ctx || !live) return;
		let last: DrawnHand | null = null;
		let raf = 0;
		let [w, h] = [0, 0];
		let colours = { line: '', match: '', edge: '', trail: '' };

		function draw() {
			raf = 0;
			if (!ctx || !el) return;
			ctx.clearRect(0, 0, el.width, el.height);
			// Nothing before the box has a size, nothing with no hand, and nothing from a frame that is not a whole hand.
			const f = last;
			if (!f || f.hand.length < 21 || !(f.aspect > 0) || !Number.isFinite(f.aspect) || w === 0 || h === 0) return;
			const scale = el.width / w;
			const at = f.hand.map((p) => coverPoint(p[0], p[1], f.aspect, w, h).map((v) => v * scale));
			const unit = Math.max(1.5, Math.min(w, h) / 160) * scale;
			ctx.lineCap = 'round';
			ctx.lineJoin = 'round';
			const way = (f.trail ?? []).map((p) => coverPoint(p[0], p[1], f.aspect, w, h).map((v) => v * scale));
			for (const [extra, colour] of [[unit * 1.5, colours.edge], [0, colours.trail]] as const) {
				ctx.strokeStyle = colour;
				for (let i = 1; i < way.length; i++) {
					ctx.lineWidth = unit * (1 + (4 * i) / way.length) + extra;
					ctx.beginPath();
					ctx.moveTo(way[i - 1][0], way[i - 1][1]);
					ctx.lineTo(way[i][0], way[i][1]);
					ctx.stroke();
				}
			}
			// The dark edge first, a little wider, then the colour on top: every line and dot keeps a thin edge.
			for (const [width, colour] of [
				[unit * 3.5, colours.edge],
				[unit * 2, f.matching ? colours.match : colours.line]
			] as const) {
				ctx.strokeStyle = colour;
				ctx.fillStyle = colour;
				ctx.lineWidth = width;
				ctx.beginPath();
				for (const [a, b] of BONES) {
					ctx.moveTo(at[a][0], at[a][1]);
					ctx.lineTo(at[b][0], at[b][1]);
				}
				ctx.stroke();
				ctx.beginPath();
				for (const [x, y] of at) {
					ctx.moveTo(x + width, y);
					ctx.arc(x, y, width, 0, Math.PI * 2);
				}
				ctx.fill();
			}
		}
		const later = () => {
			if (!raf) raf = requestAnimationFrame(draw);
		};

		const sizer = new ResizeObserver(([entry]) => {
			[w, h] = [entry.contentRect.width, entry.contentRect.height];
			el.width = Math.round(w * devicePixelRatio);
			el.height = Math.round(h * devicePixelRatio);
			const css = getComputedStyle(el);
			colours = {
				line: css.getPropertyValue('--c-surface'),
				match: css.getPropertyValue('--c-right-fill'),
				edge: css.getPropertyValue('--c-text'),
				trail: css.getPropertyValue('--c-action')
			};
			// Now, not on the next frame: a new size wiped the canvas, and this still runs before the browser paints.
			draw();
		});
		sizer.observe(el);
		// One stray frame never makes the hand or its colour blink (camera-blink).
		const steady = createSteady((d) => {
			last = d;
			matching = d?.matching ?? false;
			later();
		});
		const off = live.onFrame(steady.frame);
		return () => {
			off();
			steady.stop();
			sizer.disconnect();
			cancelAnimationFrame(raf);
			// A feed that ends while the screen stays leaves no hand behind.
			ctx.clearRect(0, 0, el.width, el.height);
			last = null;
			matching = false;
		};
	});
</script>

<canvas bind:this={canvas} class="live-skeleton" class:matching aria-hidden="true"></canvas>

<style>
	.live-skeleton {
		position: absolute;
		inset: 0;
		inline-size: 100%;
		block-size: 100%;
		pointer-events: none;
	}
	@media (prefers-reduced-motion: no-preference) {
		.live-skeleton {
			transition: filter var(--dur-slow) var(--ease-out);
		}
		.live-skeleton.matching {
			filter: drop-shadow(0 0 var(--space-2) var(--c-right-fill));
		}
	}
</style>
