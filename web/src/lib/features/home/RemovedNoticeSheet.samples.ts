// The gallery's sample state of SCR-66 (never imported by the app). The class name is a sample.
import type { RemovedNoticeState } from './RemovedNoticeSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-66',
			state: { className: 'Grade 9 FSL Club' } satisfies RemovedNoticeState,
			leads: { onOk: 'scr-09b', onJoin: 'scr-50a' }
		}
	]
} as const;
