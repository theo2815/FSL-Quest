// The gallery's sample states of SCR-42 (never imported by the app).
import type { InstallState } from './InstallSheet.state.ts';

const leads = { onAdd: null, onContinue: 'scr-09a', onTryAgain: 'scr-42a', onNotNow: 'scr-09a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-42a', state: { status: 'downloading', done: 2, total: 4 } satisfies InstallState, leads },
		{ mockup: 'scr-42b', state: { status: 'ready', total: 4 } satisfies InstallState, leads },
		{ mockup: 'scr-42c', state: { status: 'stopped' } satisfies InstallState, leads }
	]
} as const;
