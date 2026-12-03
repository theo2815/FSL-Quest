// The map set (IM-7), read by its names in manifest.json, so a later copy of refined islands (IM-15) needs no code change.
import manifest from '#shared/animations/map/manifest.json';

type MapFile = { kind: string; course?: string; route?: number; role?: string; stand_in?: boolean };
/** Every file of the map set, by its name in manifest.json (IM-7). */
export const MAP_FILES: Record<string, MapFile> = manifest.files;
const urls = import.meta.glob<string>('#shared/animations/map/**/*.svg', { query: '?url', eager: true, import: 'default' });

/** The address of a map file, by its manifest name ("fsl-alphabet/twin-peaks.svg", "palm.svg"). */
export function mapFile(name: string): string {
	const hit = Object.entries(urls).find(([path]) => path.endsWith(`/${name}`));
	if (!hit || !MAP_FILES[name]) throw new Error(`No map file ${name}`);
	return hit[1];
}

/** The island of a course's lesson (1 = the first), in Codex's route order; it repeats when a course has more
 *  lessons than islands (D17-3). */
export function islandArt(course: string, lesson: number): string {
	const route = Object.entries(MAP_FILES)
		.filter(([, file]) => file.course === course)
		.sort(([, a], [, b]) => (a.route ?? 0) - (b.route ?? 0))
		.map(([name]) => name);
	if (!route.length) throw new Error(`No islands for ${course}`);
	return route[(lesson - 1) % route.length];
}
