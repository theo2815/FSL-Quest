// The gallery's sample states of SCR-72 (never imported by the app). The class name is a sample.
import type { CreateClassState } from './CreateClassScreen.state.ts';

const leads = { onBack: 'scr-71a', onCreate: 'scr-73a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-72a', state: { status: 'type', name: 'Grade 9 FSL Club' } satisfies CreateClassState, leads },
		{ mockup: 'scr-72b', state: { status: 'empty', name: '' } satisfies CreateClassState, leads },
		{ mockup: 'scr-72c', state: { status: 'offline', name: 'Grade 9 FSL Club' } satisfies CreateClassState, leads: { ...leads, onCreate: null } }
	]
} as const;
