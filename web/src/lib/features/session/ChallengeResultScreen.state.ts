import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type ChallengeResultState = {
	header: Header;
	/** FR-35: Completed at 60% of the quiz questions with every camera item passed or skipped; Mastered only when every
	 * camera item is passed; under 60%, not completed yet. Worked out before this screen, never in it. */
	result: 'mastered' | 'completed' | 'not-completed';
	/** The quiz questions answered right, of all of them. */
	quiz: Count;
	/** How many right answers complete it (60%), shown when it is not completed yet. */
	need: number;
	/** The camera items: passed and skipped, of all of them. */
	camera: { passed: number; skipped: number; total: number };
	/** The points this run added (FR-55, FR-56); left out, none. */
	points?: number;
	/** The name of what this run opened (FR-25), such as the Final Quest; left out, nothing. */
	opened?: TextKey;
};

export type ChallengeResultEvents = {
	onClose: () => void;
	/** "Continue": on to what opened, or back to the map. */
	onContinue: () => void;
	/** "Try again": the Challenge from the start; the best result stays (FR-31). */
	onTryAgain: () => void;
	/** "Back to the map". */
	onMap: () => void;
};
