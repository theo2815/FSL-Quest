import type { Rng } from '#lib/core/clock.ts';
import type { Card, Content, Sign, Topic } from '#lib/core/content.ts';
import type { LessonId, SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { buildQuiz, type QuizInput, type QuizItem } from '#lib/core/quizBuild.ts';

/** A note step carries no text: the screen reads the lesson's intro from content. A quiz step is the item itself. */
export type Step = { kind: 'note' } | { kind: 'sign'; sign: SignId } | QuizItem | { kind: 'camera'; signs: SignId[] };
export type Activity = 'lesson' | 'challenge' | 'final' | 'practice' | 'exam' | 'redo';
/** id is the lesson's, Challenge's or Final Quest's own ID, so a replay finds its saved run. gateAfter: the last quiz step. */
export type Plan = { id: string; activity: Activity; steps: readonly Step[]; gateAfter?: number };

const kindRank = (kind: Sign['kind'] | undefined) => (kind === 'still-letter' ? 0 : kind === 'moving-letter' ? 1 : 2);
const sortCamera = (list: readonly SignId[], kinds?: Readonly<Record<SignId, Sign['kind']>>): SignId[] =>
	kinds ? [...list].sort((x, y) => kindRank(kinds[x]) - kindRank(kinds[y])) : [...list];

function sample<T>(list: readonly T[], k: number, rng?: Rng): T[] {
	if (list.length <= k) return [...list];
	if (!rng) return list.slice(0, k);
	const pool = [...list];
	const out: T[] = [];
	for (let i = 0; i < k; i++) out.push(pool.splice(rng.int(pool.length), 1)[0]);
	return out;
}

/**
 * FR-26, FR-34, FR-48: a lesson is its note (when it has an intro), one card per sign, the quiz, then the camera steps;
 * a Challenge and a Final Quest start at the quiz. A sign has a camera step only when it is on the camera list handed in,
 * so an empty list gives no camera step. A Challenge's camera step is one row item of up to 3 camera signs, and none
 * with fewer than 2 (FR-34).
 * FR-53, F-423: camera steps go still letters, then moving letters, then words; Challenge (3 signs) and Final Quest
 * (up to finalQuestCamera = 5) sample via rng before sorting easiest-first.
 * FR-134: cameraOnly (Sign Check later) is a lesson's camera steps alone: no Learn step, no quiz and no gateAfter.
 */
export function assemblePlan(a: {
	activity: Activity;
	id: string;
	intro: boolean;
	signs: readonly SignId[];
	quizItems: readonly QuizItem[];
	camera: ReadonlySet<SignId>;
	kinds?: Readonly<Record<SignId, Sign['kind']>>;
	rng?: Rng;
	maxCamera?: number;
	cameraOnly?: boolean;
}): Plan {
	const quizItems = a.cameraOnly ? [] : a.quizItems;
	const learn: Step[] = a.activity !== 'lesson' || a.cameraOnly ? [] : [...(a.intro ? [{ kind: 'note' as const }] : []), ...a.signs.map((sign) => ({ kind: 'sign' as const, sign }))];
	const onCamera = a.signs.filter((s) => a.camera.has(s));
	const camera: Step[] =
		a.activity === 'challenge'
			? onCamera.length >= 2
				? [{ kind: 'camera', signs: sortCamera(sample(onCamera, 3, a.rng), a.kinds) }]
				: []
			: a.activity === 'final'
				? sortCamera(sample(onCamera, a.maxCamera ?? onCamera.length, a.rng), a.kinds).map((s) => ({ kind: 'camera', signs: [s] }))
				: sortCamera(onCamera, a.kinds).map((s) => ({ kind: 'camera', signs: [s] }));
	const steps = [...learn, ...quizItems, ...camera];
	return quizItems.length === 0
		? { id: a.id, activity: a.activity, steps }
		: { id: a.id, activity: a.activity, steps, gateAfter: learn.length + quizItems.length - 1 };
}

/** The plan of a lesson, Challenge or Final Quest from its ID. It is saved with the run, so a resume never builds it again.
 * A practice set (FR-66 to FR-68) is one Watch and Pick question per sign of `signs`, in that order; its id is its kind. */
export function buildPlan(a: { activity: Activity; id: string; c: Content; n: Numbers; camera: ReadonlySet<SignId>; rng: Rng; signs?: readonly SignId[]; cameraOnly?: boolean }): Plan {
	const { c } = a;
	const kinds = Object.fromEntries([...c.signs].map(([id, s]) => [id, s.kind]));
	const lessonSigns = (id: LessonId) => c.lessons.get(id)?.signs ?? [];
	const topicSigns = (t: Pick<Topic, 'lessons'>) => [...new Set(t.lessons.flatMap((l) => lessonSigns(l)))];
	const cardSigns = (card: Card) => [...new Set(card.topics.flatMap((t) => topicSigns(c.topics.get(t) ?? { lessons: [] })))];
	if (a.activity === 'practice') {
		const topicOf = (s: SignId) => c.topics.get([...c.lessons.values()].find((l) => l.signs.includes(s))?.topic ?? '');
		const known = (a.signs ?? []).filter((s) => c.cards.has(topicOf(s)?.card as Card['id'])); // a sign the content no longer has is left out
		// buildQuiz's own question for one sign alone (a quiz of 1, no Match board): the other options from its topic and card.
		const one: Numbers = { ...a.n, quizSize: { ...a.n.quizSize, quick: 1 }, quizBuild: { ...a.n.quizBuild, matchOneIn: Infinity } };
		const quizItems = known.flatMap((sign, q) => {
			const tp = topicOf(sign) as Topic;
			const quiz = { activity: 'quick' as const, lesson: [sign], topic: topicSigns(tp), card: cardSigns(c.cards.get(tp.card) as Card) };
			return buildQuiz(quiz, one, a.rng).map((x) => ({ ...x, id: `q${q + 1}` }));
		});
		return assemblePlan({ activity: a.activity, id: a.id, intro: false, signs: known, quizItems, camera: a.camera, kinds });
	}
	const lesson = a.activity === 'lesson' ? c.lessons.get(a.id) : undefined;
	const topic = lesson ? c.topics.get(lesson.topic) : a.activity === 'challenge' ? [...c.topics.values()].find((t) => t.challenge.id === a.id) : undefined;
	const card = topic ? c.cards.get(topic.card) : a.activity === 'final' ? [...c.cards.values()].find((x) => x.finalQuest.id === a.id) : undefined;
	if (!card || (a.activity !== 'final' && !topic) || (a.activity === 'lesson' && !lesson)) throw new Error(`buildPlan: no ${a.activity} ${a.id}`);
	const quiz: QuizInput = { activity: a.activity === 'lesson' ? 'quick' : (a.activity as 'challenge' | 'final'), lesson: lesson?.signs ?? [], topic: topic ? topicSigns(topic) : [], card: cardSigns(card) };
	const signs = a.activity === 'lesson' ? quiz.lesson : a.activity === 'challenge' ? quiz.topic : quiz.card;
	const onCameraPool = signs.filter((s) => a.camera.has(s));
	const camCount = a.activity === 'final' ? Math.min(a.n.quizSize.finalQuestCamera, onCameraPool.length) : undefined;
	const cameraOnly = a.activity === 'lesson' && a.cameraOnly === true;
	const quizItems = cameraOnly ? [] : buildQuiz(camCount !== undefined ? { ...quiz, cameraCount: camCount } : quiz, a.n, a.rng);
	return assemblePlan({
		activity: a.activity,
		id: a.id,
		intro: lesson?.intro !== undefined,
		signs,
		quizItems,
		camera: a.camera,
		kinds,
		rng: a.rng,
		maxCamera: a.activity === 'final' ? a.n.quizSize.finalQuestCamera : undefined,
		cameraOnly
	});
}
