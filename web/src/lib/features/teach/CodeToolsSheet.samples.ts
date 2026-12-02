// The gallery's sample states of SCR-74's tools (never imported by the app). The code is a sample.
import type { CodeToolsState } from './CodeToolsSheet.state.ts';

const tools = { code: 'HX7RP3', codeOn: true, offline: false };
const leads = { onCopy: null, onSwitch: null, onReset: 'scr-74b', onDone: 'scr-73b' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-74a', state: tools satisfies CodeToolsState, leads: { ...leads, onSwitch: 'scr-74c' } },
		{ mockup: 'scr-74c', state: { ...tools, codeOn: false } satisfies CodeToolsState, leads: { ...leads, onSwitch: 'scr-74a' } },
		{ mockup: 'scr-74d', state: { ...tools, offline: true } satisfies CodeToolsState, leads: { ...leads, onReset: null } }
	]
} as const;
