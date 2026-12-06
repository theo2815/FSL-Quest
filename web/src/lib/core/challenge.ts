// A Challenge's status and its close call (F-059, F-183; FR-34, FR-35, FR-48). Examples: shared/rules/challenge-status.json,
// close-call.json.
import type { Numbers } from './numbers.ts';
import { lessonStatus, type Status } from './rules/lessonStatus.ts';

/** FR-35: the lesson rule applied to a Challenge; with no camera item (cameraSigns 0) the quiz alone decides (FR-48). */
export const challengeStatus = (i: Parameters<typeof lessonStatus>[0]): Status => lessonStatus(i);

/** A result at or under numbers.json challenge.closeCallPercent, in whole numbers: Bao says a softer line. */
export const closeCall = (correct: number, total: number, n: Numbers): boolean => correct * 100 <= total * n.challenge.closeCallPercent;
