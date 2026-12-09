// The hashed model addresses the build serves, from vite-plugins/shared-files.ts ('' for a file that is not there).
declare module 'virtual:fslq-models' {
	const models: { checker: string; hand: string; wasmDir: string };
	export default models;
}
