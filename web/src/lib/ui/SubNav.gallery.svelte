<script lang="ts">
	// Gallery entry of SubNav, inside AppFrame with a long title: a teacher's class page with its content (a side list
	// at 1366 px), and a student's class page links on their own.
	import AppFrame from './AppFrame.svelte';
	import SubNav from './SubNav.svelte';
	import TopBar from './TopBar.svelte';
	import Instruction from './Instruction.svelte';
	import InlineStatus from './InlineStatus.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="frames">
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'back', label: t('btn.back') }} />{/snippet}
				<SubNav
					label={t('s53.sections')}
					links={[
						{ label: t('s73.work'), icon: 'clipboard-list', current: true },
						{ label: t('s73.students'), icon: 'users' },
						{ label: t('s73.results'), icon: 'trophy' },
						{ label: t('s73.tools'), icon: 'key-round' }
					]}
				>
					<Instruction icon="clipboard-list" text={t('s53.ins')} />
					<InlineStatus icon="lock-open" text={t('s73.on')} />
				</SubNav>
			</AppFrame>
		</div>
		<small>with its content: Work is this page</small>
	</div>
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'back', label: t('btn.back') }} />{/snippet}
				<SubNav
					label={t('s53.sections')}
					links={[
						{ label: t('s53.work'), icon: 'clipboard-list' },
						{ label: t('s53.board'), icon: 'trophy', current: true },
						{ label: t('s53.results'), icon: 'list-checks' }
					]}
				/>
			</AppFrame>
		</div>
		<small>the links alone: Leaderboard is this page</small>
	</div>
</div>
