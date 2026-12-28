<script lang="ts" module>
	export type InAppKey = `inapp.${'why' | 'progress' | 'open' | 'else' | 'how' | 'step.menu' | 'step.choose' | 'step.copy' | 'copy' | 'copied' | 'notcopied'}`;
</script>

<script lang="ts">
	// The way out of a browser inside another app (Messenger, Facebook, ...), where the camera may not work: use it
	// anywhere as <InAppGuide {t} />. It draws nothing in a plain browser, and never stands in for a screen's own buttons.
	// The button is there only where it is known to open the browser; the steps and the link are there in every app.
	import { inAppBrowser, openLink, type InApp } from './inapp.ts';
	import Button from './Button.svelte';
	import Disclosure from './Disclosure.svelte';
	import Facts from './Facts.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Note from './Note.svelte';

	type Props = {
		/** The text loader's t (ui holds no words). */
		t: (key: InAppKey) => string;
		/** The steps start folded away: the camera has not failed, and it may well work. */
		brief?: boolean;
		/** The page to open; left out, this page. */
		url?: string;
		/** Gallery only: the browser to draw the guide for. */
		browser?: InApp;
	};
	let { t, brief = false, url = globalThis.location?.href ?? '', browser = inAppBrowser() }: Props = $props();

	let link = $state<HTMLElement>();
	let copied = $state<'yes' | 'no'>();
	async function copy() {
		try {
			await navigator.clipboard.writeText(url);
			copied = 'yes';
		} catch {
			// Many apps refuse the call above. The link stays selected, so it can also be copied by hand.
			getSelection()?.selectAllChildren(link!);
			copied = document.execCommand('copy') ? 'yes' : 'no';
		}
	}
</script>

{#if browser}
	<div class="guide" data-in-app-guide>
		<Note text="{t('inapp.why')} {t('inapp.progress')}" />
		{#if browser.opens}<Button kind={brief ? 'second' : 'main'} icon="globe" label={t('inapp.open')} onclick={() => (location.href = openLink(url))} />{/if}
		<Disclosure label={t(browser.opens ? 'inapp.else' : 'inapp.how')} open={!brief && !browser.opens}>
			<Facts
				items={[
					{ icon: 'menu', text: t('inapp.step.menu') },
					{ icon: 'globe', text: t('inapp.step.choose') },
					{ icon: 'copy', text: t('inapp.step.copy') }
				]}
			/>
			<p class="link" bind:this={link}>{url}</p>
			<Button kind="second" icon="copy" label={t('inapp.copy')} onclick={copy} />
			<div role="status">
				{#if copied}<InlineStatus icon={copied === 'yes' ? 'circle-check' : 'info'} tone={copied === 'yes' ? 'right' : 'plain'} status="link-{copied}" text={t(copied === 'yes' ? 'inapp.copied' : 'inapp.notcopied')} />{/if}
			</div>
		</Disclosure>
	</div>
{/if}

<style>
	.guide {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
	}
	.link {
		margin: 0;
		overflow-wrap: anywhere;
		-webkit-user-select: all;
		user-select: all;
	}
</style>
