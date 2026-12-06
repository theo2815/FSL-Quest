<script lang="ts">
	// SCR-03 at its own address (S2-19, F-010): the privacy notice, read only, with only Back. Its other events belong
	// to the sign-up version, which S4 opens.
	import PrivacyNoticeScreen from '#lib/features/account/PrivacyNoticeScreen.svelte';
	import { getDeps } from '../wiring.ts';

	const { nav } = getDeps();
	const none = () => {};
</script>

<PrivacyNoticeScreen state={{ status: 'read' }} onBack={() => nav.settings()} onAgree={none} onNotNow={none} onTryAgain={none} onGuest={none} />
