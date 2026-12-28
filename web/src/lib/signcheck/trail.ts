// The steps of the newest opening of the camera check, for the text the Sign Check test page copies (dev and study builds,
// phone-camera-web): seconds, a fixed step name and the browser's own error words. No picture, hand point or sign (FR-41,
// FR-42). It lives in this page's memory only: nothing here is stored or sent.
let from = 0;
let lines: string[] = [];

export function beginTrail(): void {
	from = performance.now();
	lines = [];
}

export function note(step: string, error?: unknown): void {
	const words = error instanceof Error ? `${error.name} ${error.message}` : typeof error === 'string' ? error : '';
	// No address: on a developer's own server it can hold the name of the person's folder.
	const why = words && `: ${words.replace(/\w+:\/\/\S+/g, '<address>')}`.slice(0, 160);
	lines.push(`${((performance.now() - from) / 1000).toFixed(1)} s ${step}${why}`);
}

export const trail = (): readonly string[] => lines;
