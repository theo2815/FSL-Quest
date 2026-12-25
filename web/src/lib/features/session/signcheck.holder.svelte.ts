// The Sign Check later holder (S3-14a; FR-134, FR-32; F-198, F-199, F-268, F-191): the camera-only run of a lesson whose
// quiz is passed and whose Sign Check is not. The run lives in memory only; each camera answer merges into the lesson's
// best row, which never lowers its quiz fields. The rules stay in core.
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Content } from '#lib/core/content.ts';
import { buildPlan, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState } from '#lib/core/engine/state.ts';
import { bestOf, startRun } from '#lib/core/engine/step.ts';
import type { CardId, LessonId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { signCheckLater } from '#lib/core/signCheckLater.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import { findLesson } from '#lib/data/content.ts';
import type { Store } from '#lib/data/store.ts';
import { lang } from '#lib/data/text.svelte.ts';
import type { SignCheckerFactory } from '#lib/signcheck/index.ts';
import { afterOutcome, cameraView, createCameraRun, outcomeNote, type CameraOutcome, type CameraView } from './camerarun.ts';
import { lessonHeader } from './main.ts';
import { awardBadges, noteCameraSign } from './quizview.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type SignCheckLaterDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	checker: SignCheckerFactory;
	nav: { course(card: CardId): void; home(replace?: boolean): void };
};
export type SignCheckLaterView = Exclude<CameraView, { screen: 'item-not-passed' }> | { screen: 'missing' } | { screen: 'store-failed' } | { screen: 'loading' };
export type SignCheckLaterHolder = {
	readonly view: SignCheckLaterView;
	start(): Promise<void>;
	stop(): void;
};

export function createSignCheckLaterHolder(d: SignCheckLaterDeps, lessonId: LessonId): SignCheckLaterHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	const lesson = findLesson(d.content, lessonId);
	const card = lesson && (d.content.topics.get(lesson.topic)?.card as CardId);
	let failed = $state(false);
	let missing = $state(false);
	let run = $state.raw<{ plan: Plan; state: RunState }>(); // in memory only: this run is never saved
	let camTick = $state(0);
	let stopped = false;

	function beginStep(plan: Plan, state: RunState) {
		const s = plan.steps[state.index];
		if (!stopped && state.phase === 'camera' && s?.kind === 'camera') cameraRun.begin([...s.signs]);
	}

	async function onOutcome(o: CameraOutcome) {
		if (stopped || !run) return;
		const { plan } = run;
		const after = afterOutcome(plan, run.state, o, d.clock());
		run = { plan, state: after };
		const last = o.t === 'item-over' && after.phase === 'done';
		try {
			const note = outcomeNote(o);
			if (note && 'sign' in o) await noteCameraSign(d.store, o.sign, note, d.clock());
			// The store merges field by field, so the run's zero quiz fields never lower the row (FR-31).
			await d.store.best.save(lessonId, bestOf(plan, after, n));
			if (last && !stopped) await awardBadges(d, camera, after.savedAt);
		} finally {
			// Even when a write failed, the run moves on: the camera screen is gone and nothing else offers a way out.
			if (!stopped && o.t === 'item-over') {
				if (after.phase === 'camera') beginStep(plan, after);
				else if (card) d.nav.course(card);
			}
		}
	}

	const cameraRun = createCameraRun({
		checker: d.checker,
		numbers: n,
		clock: d.clock,
		activity: 'lesson',
		onOutcome
	});
	cameraRun.onChange(() => {
		camTick += 1;
	});

	/** Opens from what is saved; rows that cannot be read show the failed card, whose Try again starts here again. */
	async function start() {
		failed = false;
		try {
			await d.store.check();
			await open();
		} catch {
			failed = true;
		}
	}

	async function open() {
		if (stopped) return;
		if (!lesson || !card) {
			missing = true; // an address anyone can type: no row is written for it
			return;
		}
		const best = await d.store.best.get(lessonId);
		if (stopped) return;
		if (
			!signCheckLater({
				best,
				cameraSigns: lesson.signs.filter((s) => camera.has(s)).length
			})
		) {
			d.nav.home(true); // not offered for this lesson: no camera starts and nothing is written
			return;
		}
		const plan = buildPlan({
			activity: 'lesson',
			id: lessonId,
			c: d.content,
			n,
			camera,
			rng: d.rng,
			cameraOnly: true
		});
		run = { plan, state: startRun(plan, d.clock()) };
		beginStep(plan, run.state);
	}

	const onClose = () => {
		cameraRun.stop();
		if (card) d.nav.course(card);
	};
	const stop = () => {
		stopped = true;
		cameraRun.stop();
	};

	function view(): SignCheckLaterView {
		void camTick;
		if (failed) return { screen: 'store-failed' };
		if (missing) return { screen: 'missing' };
		if (!run || !lesson) return { screen: 'loading' };
		const l = lang();
		const header = lessonHeader({
			name: lesson.name[l],
			part: 2,
			noCamera: false,
			offline: !d.online(),
			cameraOff: !cameraRun.cameraOn
		});
		const cam = cameraView({
			run: cameraRun,
			c: d.content,
			plan: run.plan,
			state: run.state,
			header,
			l,
			n,
			onClose
		});
		return cam && cam.screen !== 'item-not-passed' ? cam : { screen: 'loading' };
	}

	return {
		get view() {
			return view();
		},
		start,
		stop
	};
}
