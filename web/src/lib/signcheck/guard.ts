// The tracker worker's own wall: a request to another origin is refused before the network sees it (F-290). It holds on
// every server, also `vite dev` and `vite preview`, which send no header policy; on the deployed site the policy of
// static/_headers stands in front of it. The three ways out are reached by name, so this file names none (F-437).
export type GuardScope = { location: { href: string }; navigator?: object } & Record<string, unknown>;

const WAYS_OUT = ['fetch', 'XMLHttpRequest', 'sendBeacon'] as const;

type Send = (input: unknown, init?: unknown) => Promise<unknown>;
type Opener = new () => { open(method: string, url: string, ...rest: unknown[]): void };

/** The address resolved against base when it is of ownOrigin, else null. An opaque origin ('null') owns nothing. */
export function ownAddress(address: unknown, base: string, ownOrigin: string): string | null {
	try {
		const url = new URL(String(address), base);
		return ownOrigin !== 'null' && url.origin === ownOrigin ? url.href : null;
	} catch {
		return null;
	}
}

export function guardNetwork(scope: GuardScope, ownOrigin: string): void {
	const [get, xhr, beacon] = WAYS_OUT;
	// The address is read once and the resolved one is passed on, so an object cannot show one address and send to another.
	const resolve = (address: unknown) => ownAddress(address, scope.location.href, ownOrigin);

	const realSend = (scope[get] as Send).bind(scope);
	// A redirect is refused too: an own address could otherwise lead the request to another origin.
	scope[get] = (input: unknown, init?: object) => {
		const sure = { ...init, redirect: 'error' };
		if (input instanceof Request) return resolve(input.url) ? realSend(input, sure) : Promise.reject(new TypeError(`refused: ${input.url}`));
		const url = resolve(input);
		return url ? realSend(url, sure) : Promise.reject(new TypeError('refused: another origin'));
	};

	if (typeof scope[xhr] === 'function') {
		const Real = scope[xhr] as Opener;
		scope[xhr] = class extends Real {
			open(method: string, address: string, ...rest: unknown[]) {
				const url = resolve(address);
				if (!url) throw new TypeError('refused: another origin');
				super.open(method, url, ...rest);
			}
		};
	}

	const nav = scope.navigator as Record<string, unknown> | undefined;
	if (nav && typeof nav[beacon] === 'function') {
		const realBeacon = (nav[beacon] as (url: string, data?: unknown) => boolean).bind(nav);
		nav[beacon] = (address: unknown, data?: unknown) => {
			const url = resolve(address);
			return url ? realBeacon(url, data) : false;
		};
	}
}
