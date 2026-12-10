import type { SignId } from '#lib/core/ids.ts';
import type { Intent, Outcome } from '#lib/data/accuracy.ts';
import type { TallyLine } from './tally.ts';

// SCR-43 Test mode (S3-20b, FR-129): what the screen shows. A study build only.
export type AccuracyTestState = {
	view: 'idle' | 'trying' | 'result' | 'problem';
	signs: { id: SignId; label: string; chosen: boolean }[];
	intent: Intent;
	outcome?: Outcome;
	lines: TallyLine[];
	/** The file name of the last save. */
	savedName?: string;
	/** The study store could not be read or written; the counts are as they were. */
	failed?: boolean;
};

export type AccuracyTestEvents = {
	onBack: () => void;
	onPickSign: (id: SignId) => void;
	onIntent: (intent: Intent) => void;
	onTry: () => void;
	onSave: () => void;
	onClear: () => void;
};
