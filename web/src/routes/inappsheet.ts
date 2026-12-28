// Whether the first-visit sheet of a browser inside another app is still to be shown: Home's own sheets wait for it.
import { wasShown } from '#lib/data/settings.svelte.ts';
import { inAppBrowser } from '#lib/ui/inapp.ts';

export const IN_APP_SHEET = 'in-app-guide';
export const inAppSheetDue = (): boolean => inAppBrowser() !== undefined && !wasShown(IN_APP_SHEET);
