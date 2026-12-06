<script lang="ts">
	// SCR-38 at its own address (S2-19, F-010): a guest's settings.
	import { createSettingsHolder } from '#lib/features/settings/settings.holder.svelte.ts';
	import SettingsScreen from '#lib/features/settings/SettingsScreen.svelte';
	import { getDeps } from '../wiring.ts';

	const holder = createSettingsHolder(getDeps());
</script>

<SettingsScreen state={holder.state} {...holder.events} />
