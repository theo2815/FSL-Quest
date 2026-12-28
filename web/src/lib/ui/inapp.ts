// Tells a browser inside another app (Messenger, Facebook, Instagram, TikTok, ...) from its name, on the device only:
// nothing is sent or stored (FR-42). Some of these give a page no camera, and what they save stays in them.
// shortcut: goes by the name, so an app that hides itself is missed; add its word here when one is seen.
const APPS = /FBAN\/|FBAV\/|FB_IAB\/|Instagram|musical_ly|trill_|BytedanceWebview|\bLine\/|LinkedInApp|Snapchat|\bTwitter|MicroMessenger/;
// Android apps where the link below opens the phone's browser, by the list of github.com/shalanah/inapp-debugger. In
// another app it can do nothing or leave the page for an error page, so there the guide gives only the steps.
const LINK_OPENS = /FB_IAB\/|Instagram|\bLine\//;

/** opens: `openLink` opens the phone's own browser from here. Undefined in a plain browser. */
export type InApp = { opens: boolean };

export function inAppBrowser(name = globalThis.navigator?.userAgent ?? ''): InApp | undefined {
	const android = /Android/.test(name);
	// "; wv)" is Android's own mark of a page inside an app.
	if (!APPS.test(name) && !(android && name.includes('; wv)'))) return undefined;
	return { opens: android && LINK_OPENS.test(name) };
}

/** Android's link that hands this address to the phone's own browser. */
export const openLink = (url: string): string => {
	const { protocol, host, pathname, search } = new URL(url);
	return `intent://${host}${pathname}${search}#Intent;scheme=${protocol.slice(0, -1)};end`;
};
