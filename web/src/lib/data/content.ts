// The content, bundled from shared/content/ (one file per sign, lesson, topic and card, and the camera list).
// A stored ID that is no longer in the content gives undefined, never an error (design § 3).
import { cameraSigns, type BuildKind, type CameraEntry, type Card, type Content, type Lesson, type Sign, type Topic } from '#lib/core/content.ts';
import type { LangCode, LessonId, SignId } from '#lib/core/ids.ts';

// The highest content file version this loader reads; a newer file needs a newer app.
const KNOWN_VERSION = 1;

const files = import.meta.glob(['#shared/content/**/*.json', '!#shared/content/schemas/**'], { eager: true, import: 'default' });

/** The content from files keyed by path; loadContent passes the bundled files. */
export function contentFrom(files: Record<string, unknown>, kind: BuildKind): Content {
	// One map per folder, by the file's ID.
	const byId = <T extends { id: string }>(folder: string) =>
		new Map(
			Object.entries(files)
				.filter(([path]) => path.includes(`content/${folder}/`))
				.map(([, file]) => [(file as T).id as T['id'], file as T])
		);
	for (const [path, file] of Object.entries(files)) {
		const { version } = file as { version: number };
		if (version > KNOWN_VERSION) throw new Error(`content: ${path} has version ${version}; this app reads up to ${KNOWN_VERSION}`);
	}
	const list = Object.entries(files).find(([path]) => path.endsWith('/camera-list.json'))?.[1] as { signs: CameraEntry[] } | undefined;
	const all: Content = {
		version: KNOWN_VERSION,
		signs: byId<Sign>('signs'),
		lessons: byId<Lesson>('lessons'),
		topics: byId<Topic>('topics'),
		cards: byId<Card>('cards'),
		camera: list?.signs ?? []
	};
	const on = cameraSigns(all, kind);
	return { ...all, camera: all.camera.filter((e) => on.has(e.sign)) };
}

export const loadContent = (kind: BuildKind): Content => contentFrom(files, kind);
export const findSign = (c: Content, id: SignId): Sign | undefined => c.signs.get(id);
export const findLesson = (c: Content, id: LessonId): Lesson | undefined => c.lessons.get(id);
export const meaning = (s: Sign, lang: LangCode): string => s.meaning[lang];
export const howTo = (s: Sign, lang: LangCode): readonly [string, string, string] => [s.howTo[0][lang], s.howTo[1][lang], s.howTo[2][lang]];
