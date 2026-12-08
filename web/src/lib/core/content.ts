import type { CardId, ChallengeId, FinalQuestId, LangCode, LessonId, SignId, TopicId } from './ids.ts';

// The content as loaded from shared/content/ (field names follow shared/content/schemas/).
export type BuildKind = 'dev' | 'study' | 'normal';
export type Localized = Record<LangCode, string>;
export type Sign = {
	id: SignId;
	kind: 'still-letter' | 'moving-letter' | 'word';
	meaning: Localized;
	howTo: readonly [Localized, Localized, Localized];
	mistake: Localized;
	also?: Localized;
	tip?: Localized;
	media?: { video?: string; photo?: string; quizPhoto?: string };
	draft: boolean;
};
export type Lesson = { id: LessonId; topic: TopicId; name: Localized; signs: readonly SignId[]; intro?: { note: Localized } };
export type Topic = { id: TopicId; card: CardId; name: Localized; lessons: readonly LessonId[]; challenge: { id: ChallengeId } };
export type Card = { id: CardId; name: Localized; covers: Localized; topics: readonly TopicId[]; finalQuest: { id: FinalQuestId } };
export type CameraEntry = { sign: SignId; state: 'draft' | 'passed'; test?: Readonly<Record<string, unknown>> };
export type Content = {
	version: number;
	signs: ReadonlyMap<SignId, Sign>;
	lessons: ReadonlyMap<LessonId, Lesson>;
	topics: ReadonlyMap<TopicId, Topic>;
	cards: ReadonlyMap<CardId, Card>;
	camera: readonly CameraEntry[];
};

/** The signs this build checks with the camera: a passed entry always, a draft one only in a dev or study build. */
export function cameraSigns(c: Content, kind: BuildKind): ReadonlySet<SignId> {
	return new Set(c.camera.filter((e) => e.state === 'passed' || kind !== 'normal').map((e) => e.sign));
}
