import type { TextKey } from '#lib/data/text.svelte.ts';
import type { CourseId, ExamSign, ExamType } from './main.ts';

export type ExamPickState = {
	/** The exam's name, as typed (FR-20). No requirement names this field (plan § Fields for AR-2). */
	name: string;
	/** The app's own signs by course, each marked on the camera list or not (FR-47, FR-91). */
	courses: { course: CourseId; signs: ExamSign[] }[];
	/** The picked signs, in the order they were picked (the tray). None: "Next" is off and says why. */
	picked: TextKey[];
	/** The ticked question types. Sign Check is off, with its reason, when no picked sign is on the camera list. */
	types: ExamType[];
};

export type ExamPickEvents = {
	onBack: () => void;
	/** A sign was ticked or unticked. */
	onPick: (sign: TextKey, chosen: boolean) => void;
	/** A question type was ticked or unticked. */
	onType: (type: ExamType, chosen: boolean) => void;
	/** "Next", to the time and the rules, with the name as typed. Off while no sign is picked. */
	onNext: (name: string) => void;
};
