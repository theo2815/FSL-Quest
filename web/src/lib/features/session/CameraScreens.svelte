<script lang="ts">
	// Shared switcher for the seven camera screens and ItemNotPassedScreen (S3-12a).
	import CameraPermissionScreen from './CameraPermissionScreen.svelte';
	import CameraProblemScreen from './CameraProblemScreen.svelte';
	import CheckerLoadingScreen from './CheckerLoadingScreen.svelte';
	import ItemNotPassedScreen from './ItemNotPassedScreen.svelte';
	import SignCheckReadyScreen from './SignCheckReadyScreen.svelte';
	import SigningScreen from './SigningScreen.svelte';
	import SignMissedScreen from './SignMissedScreen.svelte';
	import SignPassedScreen from './SignPassedScreen.svelte';
	import type { CameraView } from './camerarun.ts';

	let { view }: { view: CameraView } = $props();
</script>

{#if view.screen === 'camera-permission'}
	<CameraPermissionScreen state={view.state} {...view.events} />
{:else if view.screen === 'checker-loading'}
	<CheckerLoadingScreen state={view.state} {...view.events} />
{:else if view.screen === 'sign-check-ready'}
	<SignCheckReadyScreen state={view.state} feed={view.live} cue={view.cue} {...view.events} />
{:else if view.screen === 'signing'}
	<SigningScreen state={view.state} feed={view.live} cue={view.cue} {...view.events} />
{:else if view.screen === 'sign-passed'}
	<SignPassedScreen state={view.state} {...view.events} />
{:else if view.screen === 'sign-missed'}
	<SignMissedScreen state={view.state} feed={view.live} cue={view.cue} {...view.events} />
{:else if view.screen === 'camera-problem'}
	<CameraProblemScreen state={view.state} {...view.events} />
{:else}
	<ItemNotPassedScreen state={view.state} {...view.events} />
{/if}
