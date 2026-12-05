// FR-125: whether the device is online, for the screens that need the internet.
// shortcut: navigator.onLine only says a network exists, not that the internet is reachable; replace it if the pilot shows a false "online"
const net = $state({ on: globalThis.navigator?.onLine !== false });

if (typeof addEventListener === 'function') {
	addEventListener('online', () => (net.on = true));
	addEventListener('offline', () => (net.on = false));
}

export const online = (): boolean => net.on;
