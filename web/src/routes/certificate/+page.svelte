<script lang="ts">
	// The certificate address (S2-23; F-025, FR-63). S2 has no account, so every learner is a guest: a guest who passed a
	// Final Quest is told the certificate needs an account, with no sign-up button until accounts exist (S4). The course
	// is ?card=, else the Final Quest passed most recently; with none passed it goes to Home. The certificate is S4's.
	import { page } from '$app/state';
	import { CARDS } from '#lib/core/unlock.ts';
	import CertificateNeedsAccountScreen from '#lib/features/certificate/CertificateNeedsAccountScreen.svelte';
	import StoreFailed from '../StoreFailed.svelte';
	import { getDeps } from '../wiring.ts';

	const d = getDeps();
	let shown = $state(false);
	let failed = $state(false);
	async function load() {
		failed = false;
		try {
			await d.store.check();
		} catch {
			failed = true;
			return;
		}
		const best = await d.store.best.all();
		// ?card= is outside input: only a course whose Final Quest is passed counts.
		const passed = CARDS.flatMap((card) => {
			const row = best.get(d.content.cards.get(card)?.finalQuest.id ?? '');
			return row?.completed && row.passedAt ? [{ card, at: row.passedAt }] : [];
		});
		const asked = passed.find((p) => p.card === page.url.searchParams.get('card'));
		const card = asked ?? passed.sort((a, b) => (a.at < b.at ? 1 : -1))[0];
		if (card) shown = true;
		else d.nav.home(true);
	}
	$effect(() => void load());
</script>

{#if shown}
	<CertificateNeedsAccountScreen state={{ title: 's10.final', offline: false }} onClose={() => d.nav.home()} onNotNow={() => d.nav.home()} />
{:else if failed}
	<StoreFailed onTryAgain={() => void load()} />
{/if}
