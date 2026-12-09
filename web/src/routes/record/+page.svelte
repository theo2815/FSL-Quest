<script lang="ts">
	// The recorder of hand points (S3-16): a study build only. Elsewhere the study wall (S3-07c) stubs this import.
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import RecorderScreen from '#lib/features/recorder/RecorderScreen.svelte';
</script>

<RecorderScreen onClose={() => goto(resolve('/'))} />
