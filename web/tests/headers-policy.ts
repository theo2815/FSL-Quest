// Shared reader and checker for web/static/_headers (S3-07a, FR-42, NFR-20, F-275, F-256).
// Plain module with no Playwright import so both Playwright specs and selftest plants can call it.

export interface HeaderBlock {
	pattern: string;
	headers: Record<string, string>;
}

/** Splits a Cloudflare Pages _headers file into blocks: a non-indented line starts a block, indented Name: value lines fill it. */
export function blocks(text: string): HeaderBlock[] {
	const out: HeaderBlock[] = [];
	let current: HeaderBlock | null = null;
	for (const raw of text.replace(/\r\n?/g, '\n').split('\n')) {
		if (!raw.trim() || raw.trimStart().startsWith('#')) continue;
		if (!/^\s/.test(raw)) {
			current = { pattern: raw.trim(), headers: {} };
			out.push(current);
			continue;
		}
		if (!current) continue;
		const match = /^\s+([\w-]+):\s*(.+?)\s*$/.exec(raw);
		if (!match) continue;
		const [, name, value] = match;
		const lower = name.toLowerCase();
		const existing = Object.keys(current.headers).find((key) => key.toLowerCase() === lower);
		if (existing) current.headers[existing] = `${current.headers[existing]}, ${value}`;
		else current.headers[name] = value;
	}
	return out;
}

function matchesPattern(pattern: string, path: string): boolean {
	const escaped = pattern.replace(/[.+?^${}()|[\]\\]/g, '\\$&').replaceAll('*', '.*');
	return new RegExp(`^${escaped}$`).test(path);
}

/** Returns every header from every block whose pattern matches path, in file order; duplicates join as "first, second". */
export function headersFor(text: string, path: string): Record<string, string> {
	const out: Record<string, string> = {};
	const keys = new Map<string, string>();
	for (const block of blocks(text)) {
		if (!matchesPattern(block.pattern, path)) continue;
		for (const [name, value] of Object.entries(block.headers)) {
			const lower = name.toLowerCase();
			const existing = keys.get(lower);
			if (existing) out[existing] = `${out[existing]}, ${value}`;
			else {
				keys.set(lower, name);
				out[name] = value;
			}
		}
	}
	return out;
}

/** Checks every block of a _headers file against the project's CSP rules (F-275, F-256). */
export function problems(text: string): string[] {
	const parsed = blocks(text);
	if (parsed.length === 0) return ['(file): no header blocks found'];
	const issues: string[] = [];
	let currentPattern = '(file)';
	for (const raw of text.replace(/\r\n?/g, '\n').split('\n')) {
		if (!raw.trim() || raw.trimStart().startsWith('#')) continue;
		if (!/^\s/.test(raw)) {
			currentPattern = raw.trim();
			continue;
		}
		if (!/^\s+([\w-]+):\s*(.+?)\s*$/.test(raw)) {
			issues.push(`${currentPattern}: disallowed header line "${raw.trim()}"`);
		}
	}
	for (const { pattern, headers } of parsed) {
		if (Object.keys(headers).some((key) => key.toLowerCase() === 'content-security-policy-report-only')) {
			issues.push(`${pattern}: Content-Security-Policy-Report-Only is forbidden`);
		}
		const cspKey = Object.keys(headers).find((key) => key.toLowerCase() === 'content-security-policy');
		if (!cspKey) {
			issues.push(`${pattern}: missing Content-Security-Policy`);
			continue;
		}
		for (const rawPolicy of headers[cspKey].split(',')) {
			const list = rawPolicy
				.split(';')
				.map((part) => part.trim())
				.filter(Boolean)
				.map((part) => {
					const [rawName, ...sources] = part.split(/\s+/);
					return { name: rawName.toLowerCase(), sources };
				});
			const seen = new Set<string>();
			let hasConnectSrc = false;
			let hasScriptSrc = false;
			let hasWorkerSrc = false;
			for (const { name, sources } of list) {
				if (seen.has(name)) {
					issues.push(`${pattern}: duplicate directive ${name}`);
				}
				seen.add(name);
				if (name === 'report-uri' || name === 'report-to') {
					issues.push(`${pattern}: ${name} is forbidden`);
				}
				for (const src of sources) {
					const lower = src.toLowerCase();
					if (!/^'[a-z-]+'$/.test(src) && src !== 'data:') {
						issues.push(`${pattern}: ${name} has disallowed source ${src}`);
					}
					if (lower === "'unsafe-eval'" || lower === "'strict-dynamic'") {
						issues.push(`${pattern}: ${name} forbids ${src}`);
					}
					if (lower === "'unsafe-inline'" && name !== 'style-src-attr') {
						issues.push(`${pattern}: ${name} forbids ${src}`);
					}
					if (lower === "'wasm-unsafe-eval'" && !(name === 'script-src' && pattern !== '/*')) {
						issues.push(`${pattern}: ${name} forbids ${src}`);
					}
				}
				if (name === 'script-src') {
					hasScriptSrc = true;
					const allowed = pattern !== '/*' ? new Set(["'self'", "'wasm-unsafe-eval'"]) : new Set(["'self'"]);
					if (sources.length === 0 || sources.some((src) => !allowed.has(src))) {
						issues.push(`${pattern}: script-src allows only ${[...allowed].join(' ')} (got ${sources.join(' ') || 'nothing'})`);
					}
				}
				if (name === 'worker-src') {
					hasWorkerSrc = true;
					if (sources.length === 0 || sources.some((src) => src !== "'self'")) {
						issues.push(`${pattern}: worker-src allows only 'self' (got ${sources.join(' ') || 'nothing'})`);
					}
				}
				if (name === 'connect-src') {
					hasConnectSrc = true;
					if (sources.length !== 1 || sources[0] !== "'self'") {
						issues.push(`${pattern}: connect-src must be exactly 'self' (got ${sources.join(' ') || 'nothing'})`);
					}
				}
			}
			if (!hasConnectSrc) issues.push(`${pattern}: missing connect-src 'self'`);
			if (!hasWorkerSrc) issues.push(`${pattern}: missing worker-src 'self'`);
			if (pattern !== '/*' && !hasScriptSrc) issues.push(`${pattern}: missing script-src`);
		}
	}
	return issues;
}
