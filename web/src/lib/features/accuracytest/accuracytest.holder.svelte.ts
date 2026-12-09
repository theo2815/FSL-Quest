// Test mode's holder (S3-20b; FR-129, FR-54, NFR-10, NFR-11): the owner runs one try at a time on a chosen sign with a
// mark, and the answer's kind is counted in the study store. A study build only (the S3-07c wall). The camera is on only
// during a try; nothing here sends anything anywhere, and the one way a file leaves is a download on this computer.
import type { Clock } from '#lib/core/clock.ts';
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { AccuracyStore, Intent, Outcome } from '#lib/data/accuracy.ts';
import type { SignChecker, SignCheckerFactory } from '#lib/signcheck/index.ts';
import type { AccuracyTestEvents, AccuracyTestState } from './AccuracyTestScreen.state.ts';
import { tallyLines, type TallyLine } from './tally.ts';

export type AccuracyDeps = {
	checker: SignCheckerFactory;
	numbers: Numbers;
	store: AccuracyStore;
	signs: { id: SignId; label: string }[];
	clock: Clock;
	save: (name: string, text: string) => void;
	back: () => void;
};
export type AccuracyHolder = {
	readonly view: AccuracyTestState;
	readonly events: AccuracyTestEvents;
	start(): Promise<void>;
	stop(): void;
};

export function createAccuracyHolder(d: AccuracyDeps): AccuracyHolder {
	let view = $state<AccuracyTestState['view']>('idle');
	let sign = $state<SignId | undefined>(d.signs[0]?.id);
	let intent = $state<Intent>('correct');
	let outcome = $state<Outcome>();
	let lines = $state.raw<TallyLine[]>([]);
	let savedName = $state<string>();
	let running: SignChecker | null = null;
	let stopped = false;

	const reload = async () => {
		lines = tallyLines(await d.store.readTries());
	};
	const fresh = () => {
		outcome = undefined;
		savedName = undefined;
	};

	async function runTry() {
		if (stopped || running || sign === undefined || (view !== 'idle' && view !== 'result')) return;
		const chosen = sign;
		const mark = intent;
		fresh();
		view = 'trying';
		const c = (running = d.checker());
		try {
			let kind: Outcome;
			try {
				await c.start();
				kind = (await c.tryOnce(chosen, d.numbers.signCheck.tryWindowSeconds * 1000)).kind;
			} finally {
				// The camera is on only during the try, whatever its answer (FR-54).
				c.stop();
				running = null;
			}
			if (stopped) return;
			await d.store.addTry(chosen, mark, kind);
			await reload();
			outcome = kind;
			view = 'result';
		} catch {
			// The camera did not start or the try broke off: nothing was counted. Back always works.
			if (!stopped) view = 'problem';
		}
	}

	function stop() {
		stopped = true;
		running?.stop();
	}

	return {
		get view(): AccuracyTestState {
			return { view, signs: d.signs.map((s) => ({ ...s, chosen: s.id === sign })), intent, outcome, lines, savedName };
		},
		events: {
			onBack() {
				stop();
				d.back();
			},
			onPickSign(id) {
				if (d.signs.some((s) => s.id === id)) sign = id;
				fresh();
			},
			onIntent(next) {
				intent = next;
				fresh();
			},
			onTry() {
				void runTry();
			},
			onSave() {
				const name = 'accuracy-' + d.clock().slice(0, 10) + '.json';
				void d.store.exportTries().then((text) => {
					d.save(name, text);
					savedName = name;
				});
			},
			onClear() {
				void d.store.clearTries().then(() => {
					lines = [];
					fresh();
				});
			}
		},
		async start() {
			sign = d.signs[0]?.id;
			intent = 'correct';
			view = 'idle';
			await reload();
		},
		stop
	};
}

/** Saves the text as a file on this computer by a download: no upload and no share (NFR-10, NFR-11). */
export function downloadText(name: string, text: string): void {
	const url = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
	const link = document.createElement('a');
	link.href = url;
	link.download = name;
	link.click();
	// Revoked once the click has started the download.
	setTimeout(() => URL.revokeObjectURL(url), 0);
}
