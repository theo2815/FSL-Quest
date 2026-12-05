/** FR-127: asks the browser to keep this site's storage. False when it has no storage.persist, refuses, or throws. */
export async function requestPersistence(): Promise<boolean> {
	try {
		return (await globalThis.navigator?.storage?.persist?.()) === true;
	} catch {
		return false;
	}
}
