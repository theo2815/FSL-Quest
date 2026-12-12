import js from '@eslint/js';
import svelte from 'eslint-plugin-svelte';
import { defineConfig, globalIgnores } from 'eslint/config';
import globals from 'globals';
import ts from 'typescript-eslint';
import { readdirSync } from 'node:fs';

// What each part of src/lib may not import (vault _project/architecture/code-structure.md § 3).
// ui may use the tokens, fonts and icons in #shared; features may use every part but another feature.
const FORBIDDEN = {
	core: ['data', 'remote', 'signcheck', 'ui', 'features'],
	data: ['remote', 'signcheck', 'ui', 'features'],
	remote: ['signcheck', 'ui', 'features'],
	signcheck: ['data', 'remote', 'ui', 'features'],
	ui: ['core', 'data', 'remote', 'signcheck', 'features']
};
const features = readdirSync(new URL('src/lib/features/', import.meta.url), { withFileTypes: true })
	.filter((d) => d.isDirectory())
	.map((d) => d.name);
const STATIC = 'Import our own code with a static import, so the walls can check it.';
const NO_SUPABASE = { group: ['@supabase/*'], message: 'Only #lib/remote/client.ts may import @supabase/* (F-303, G-06).' };
// Test mode and the recorder exist only in a study build: only their own folders, src/routes/record and src/routes/accuracy-test may import them (F-252, F-281). One regex; S3-20a only lets data/accuracy.test.ts import its sibling (data wall ignores).
const STUDY_ONLY = '(^|/)(features/(accuracytest|recorder)(?:/|$|[?#])|data/accuracy(?:\\.ts)?(?:$|[?#]))';
const NO_STUDY = { regex: STUDY_ONLY, message: 'Test mode and the recorder exist only in a study build (F-252, F-281).' };
const SIBLING_ACCURACY = '(^|/)accuracy(?:\\.ts)?(?:$|[?#])';
const NO_SIBLING_ACCURACY = { regex: SIBLING_ACCURACY, message: NO_STUDY.message };
const STUDY_DYNAMIC = { selector: `ImportExpression[source.value=/${STUDY_ONLY.replaceAll('/', '\\/')}/i]`, message: NO_STUDY.message };
const LITERAL_DYNAMIC = { selector: 'ImportExpression:not([source.type="Literal"])', message: STATIC };
const LIB_SYNTAX = [
	{ selector: 'ImportExpression[source.value=/^#lib|\\.\\.|^\\//]', message: STATIC },
	{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
	STUDY_DYNAMIC,
	LITERAL_DYNAMIC
];
// Features reach signcheck through its index.ts, so frame data and the live parts stay inside it (LH-2, F-492). The
// files features already used before stay open: the stand-in, the picture, and the recorder's own camera and eyes.
/** @param {string[]} open the signcheck files still allowed @returns {object} */
const signcheckOnly = (open) => ({
	regex: `^#lib/signcheck/(?!(${open.map((f) => f.replaceAll('.', '\\.')).join('|')})$)`,
	message: 'Import signcheck through #lib/signcheck/index.ts (F-492).'
});
const FEATURE_SIGNCHECK = ['index.ts', 'standin.ts', 'Preview.svelte'];
const RECORDER_SIGNCHECK = [...FEATURE_SIGNCHECK, 'camera.ts', 'eyes.ts', 'load.ts', 'judge.ts'];
// The Accuracy Test and the recorder never open the live feed nor show a live part (LH-2, FR-129, F-488, F-489): every
// live type and part that index.ts exports is named Live*.
const LIVE_MESSAGE = 'The Accuracy Test and the recorder never open the live feed nor show a live part (FR-129, F-488).';
const NO_LIVE_IMPORT = { regex: '^#lib/signcheck/', importNamePattern: '^Live', message: LIVE_MESSAGE };
const NO_OPEN_LIVE = [
	{ selector: "Identifier[name='openLive']", message: LIVE_MESSAGE },
	{ selector: "Literal[value='openLive']", message: LIVE_MESSAGE },
	{ selector: 'TemplateElement[value.raw=/openLive/]', message: LIVE_MESSAGE }
];
// A built name (c['open' + 'Live']) is refused by the type check and typescript-eslint's no-unsafe-call.
const NO_LIVE_FEATURES = ['accuracytest', 'recorder'];

/**
 * The import wall of one folder. A `..` or a root path would hide which part an import reaches.
 * @param {string} files @param {string} who @param {string} forbidden a regex on the import string
 * @param {boolean} [blockSupabase=true] @param {boolean} [study=false] @param {object[]} [extra=[]]
 * @returns {import('eslint').Linter.Config}
 */
const imports = (files, who, forbidden, blockSupabase = true, study = false, extra = []) => ({
	files: [files],
	rules: {
		'no-restricted-imports': [
			'error',
			{
				patterns: [
					{ regex: '^/|(^|/)\\.\\.(/|$)', message: 'Import another folder as #lib/<part>/..., so the walls can see the part.' },
					{ regex: forbidden, caseSensitive: true, message: `${who} may not use this part (code-structure.md § 3).` },
					...(study ? [] : [NO_STUDY]),
					...(blockSupabase ? [NO_SUPABASE] : []),
					...extra
				]
			}
		]
	}
});

// Only remote and the service worker talk to the network (code-structure.md § 3, NFR-20, FR-42).
const NETWORK_MESSAGE = 'Network code lives only in #lib/remote and the service worker.';
const NETWORK = ['fetch', 'XMLHttpRequest', 'WebSocket', 'EventSource'].map((name) => ({ name, message: NETWORK_MESSAGE }));
const HANDED_IN = 'core never reads the clock or makes a random number; the clock and random numbers are handed in.';
const SOUND_MESSAGE = 'the app never needs sound (NFR-23).';
const SOUND = ['Audio', 'AudioContext'].map((name) => ({ name, message: `A sound: ${SOUND_MESSAGE}` }));
const SIGNCHECK_MESSAGE = 'Inside signcheck nothing opens a way out of the page or captures the camera (code-structure.md § 7, FR-42).';
const SIGNCHECK_BANNED = [
	'importScripts',
	'Worker',
	'SharedWorker',
	'RTCPeerConnection',
	'WebTransport',
	'WebSocketStream',
	'MediaRecorder',
	'ImageCapture',
	'open',
	'Reflect'
].map((name) => ({ name, message: SIGNCHECK_MESSAGE }));
const SIGNCHECK_GLOBAL_OBJECTS = ['frames', 'parent', 'top'];
const NO_CONSOLE = { name: 'console', message: 'Nothing here logs: a hand point or a live state never reaches the console (F-492).' };
// Only signcheck/camera.ts opens the camera, so one object ends it (FR-54, S3-15d); no code captures the screen.
const CAMERA_MESSAGE = 'Only #lib/signcheck/camera.ts opens the camera (FR-54); no code captures the screen.';
const CAMERA_PROPERTIES = ['getUserMedia', 'getDisplayMedia'].map((property) => ({ property, message: CAMERA_MESSAGE }));
const SIGNCHECK_PROPERTIES = [
	...CAMERA_PROPERTIES,
	{ property: 'sendBeacon', message: NETWORK_MESSAGE },
	{ object: 'location', property: 'assign', message: SIGNCHECK_MESSAGE },
	{ object: 'location', property: 'replace', message: SIGNCHECK_MESSAGE }
];
const WORKER_QUERY = '/\\?(?:.*&)?(?:worker|sharedworker)\\b/i';
const GLOBAL_OBJ_RE = '/^(?:globalThis|window|self|frames|parent|top)$/';
const SIGNCHECK_SYNTAX = [
	{ selector: 'ImportExpression[source.value=/^#lib|\\.\\./]', message: STATIC },
	{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
	{
		selector: 'ImportExpression:not([source.value=/^\\.\\//])',
		message: 'Inside signcheck a dynamic import() names a file of ours that starts with ./ , never an address or a variable.'
	},
	{ selector: `ImportDeclaration[source.value=${WORKER_QUERY}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `ExportNamedDeclaration[source.value=${WORKER_QUERY}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `ExportAllDeclaration[source.value=${WORKER_QUERY}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `ImportExpression[source.value=${WORKER_QUERY}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `VariableDeclarator[init.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `VariableDeclarator[init.expression.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `AssignmentExpression[right.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `AssignmentPattern[right.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `MemberExpression[property.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `MemberExpression[computed=true][object.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: `MemberExpression[computed=true][object.expression.name=${GLOBAL_OBJ_RE}]`, message: SIGNCHECK_MESSAGE },
	{ selector: "MemberExpression[computed=true][object.name='navigator']", message: SIGNCHECK_MESSAGE },
	{ selector: "MemberExpression[computed=true][object.property.name='navigator']", message: SIGNCHECK_MESSAGE },
	{ selector: "MemberExpression[object.property.name='location'][property.name=/^(assign|replace)$/]", message: SIGNCHECK_MESSAGE },
	{ selector: "AssignmentExpression[left.name='location']", message: SIGNCHECK_MESSAGE },
	{ selector: "AssignmentExpression[left.property.name='location']", message: SIGNCHECK_MESSAGE },
	{ selector: "AssignmentExpression[left.object.name='location'][left.property.name='href']", message: SIGNCHECK_MESSAGE },
	{ selector: "AssignmentExpression[left.object.property.name='location'][left.property.name='href']", message: SIGNCHECK_MESSAGE }
];
// A feature or a route never draws these itself: the ui pieces do (code-structure.md § 3).
const UI_ELEMENTS = ['button', 'a', 'dialog', 'select', 'input', 'textarea', 'table', 'progress', 'details', 'video', 'canvas'];
/** @param {string[]} elements @returns {import('eslint').Linter.RuleEntry} */
const noRawElements = (elements) => [
	'error',
	...elements.map((e) => ({
		elements: [e],
		message: `<${e}> is drawn by a piece in #lib/ui: use that piece, or add it to ui with its gallery entry (code-structure.md § 3).`
	})),
	{ elements: ['audio'], message: `<audio>: ${SOUND_MESSAGE}` }
];

export default defineConfig(
	// The website's build and test output (ignored for git in the root .gitignore).
	globalIgnores(['.svelte-kit/', 'build/', 'build-gallery/', 'build-camera/', 'test-results/', 'playwright-report/']),
	js.configs.recommended,
	ts.configs.recommendedTypeChecked,
	svelte.configs.recommended,
	{
		languageOptions: {
			parserOptions: { projectService: true },
			globals: { ...globals.browser, ...globals.node }
		},
		rules: {
			// typescript-eslint strongly recommend that you do not use the no-undef lint rule on TypeScript projects.
			// see: https://typescript-eslint.io/troubleshooting/faqs/eslint/#i-get-errors-from-the-no-undef-rule-about-global-variables-not-being-defined-even-though-there-are-no-typescript-errors
			"no-undef": 'off'
		}
	},
	{
		files: ['**/*.svelte', '**/*.svelte.ts', '**/*.svelte.js'],
		languageOptions: {
			parserOptions: {
				projectService: true,
				extraFileExtensions: ['.svelte'],
				parser: ts.parser
			}
		}
	},
	// The walls (UI build plan UB-04). A later block replaces a rule's options, so each rule is set once per file group.
	// Proven by tools/selftest/web.py.
	{
		files: ['src/**'],
		ignores: ['src/lib/**'],
		rules: {
			'no-restricted-syntax': ['error', { selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message }]
		}
	},
	{
		files: ['src/lib/**'],
		rules: {
			// The walls below read the import string, so an import on demand would slip past them.
			'no-restricted-syntax': ['error', ...LIB_SYNTAX]
		}
	},
	{
		files: ['src/*', 'src/lib/*', 'src/routes/**', 'src/service-worker/**'],
		rules: {
			'no-restricted-imports': ['error', { patterns: [NO_SUPABASE] }]
		}
	},
	...Object.entries(FORBIDDEN).map(([part, parts]) => imports(`src/lib/${part}/**`, part, `^#lib/(${parts.join('|')})/`)),
	{
		...imports('src/lib/data/**', 'data', `^#lib/(${FORBIDDEN.data.join('|')})/`, true, false, [NO_SIBLING_ACCURACY]),
		ignores: ['src/lib/data/accuracy.ts', 'src/lib/data/accuracy.test.ts'],
		rules: {
			...imports('src/lib/data/**', 'data', `^#lib/(${FORBIDDEN.data.join('|')})/`, true, false, [NO_SIBLING_ACCURACY]).rules,
			'no-restricted-syntax': [
				'error',
				{ selector: 'ImportExpression[source.value=/^#lib|\\.\\.|^\\//]', message: STATIC },
				{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
				STUDY_DYNAMIC,
				{ selector: `ImportExpression[source.value=/${SIBLING_ACCURACY.replaceAll('/', '\\/')}/i]`, message: NO_STUDY.message },
				LITERAL_DYNAMIC
			]
		}
	},
	{
		...imports('src/lib/remote/client.ts', 'remote', `^#lib/(${FORBIDDEN.remote.join('|')})/`, false),
		rules: {
			...imports('src/lib/remote/client.ts', 'remote', `^#lib/(${FORBIDDEN.remote.join('|')})/`, false).rules,
			'no-restricted-syntax': [
				'error',
				{ selector: 'ImportExpression[source.value=/^#lib|\\.\\.|^\\//]', message: STATIC },
				STUDY_DYNAMIC,
				LITERAL_DYNAMIC,
				{
					selector: "ImportDeclaration[source.value=/^@supabase\\//][importKind!='type']",
					message: 'Load the Supabase client on demand: import() it inside makeClient'
				},
				{ selector: 'ExportNamedDeclaration[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
				{ selector: 'ExportAllDeclaration[source.value=/^@supabase\\//]', message: NO_SUPABASE.message }
			]
		}
	},
	...features.map((f) =>
		imports(`src/lib/features/${f}/**`, `the ${f} feature`, `^#lib/features/(?!${f}/)`, true, NO_LIVE_FEATURES.includes(f), [
			signcheckOnly(f === 'recorder' ? RECORDER_SIGNCHECK : FEATURE_SIGNCHECK),
			...(NO_LIVE_FEATURES.includes(f) ? [NO_LIVE_IMPORT] : [])
		])
	),
	{
		files: ['src/*', 'src/lib/*', 'src/lib/features/*', 'src/routes/**', 'src/service-worker/**'],
		ignores: ['src/routes/record/**', 'src/routes/accuracy-test/**'],
		rules: {
			'no-restricted-imports': ['error', { patterns: [NO_SUPABASE, NO_STUDY] }],
			'no-restricted-syntax': [
				'error',
				{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
				STUDY_DYNAMIC,
				LITERAL_DYNAMIC
			]
		}
	},
	{
		files: NO_LIVE_FEATURES.map((f) => `src/lib/features/${f}/**`),
		rules: { 'no-restricted-syntax': ['error', ...LIB_SYNTAX, ...NO_OPEN_LIVE] }
	},
	// The recorder's route gets the same wall as its feature: no live part, no live feed (FR-129, F-489).
	{
		files: ['src/routes/record/**'],
		rules: {
			'no-restricted-imports': ['error', { patterns: [NO_SUPABASE, NO_LIVE_IMPORT, signcheckOnly(['index.ts'])] }],
			'no-restricted-syntax': [
				'error',
				{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
				{ selector: 'ImportExpression[source.value=/^#lib\\/signcheck\\//]', message: LIVE_MESSAGE },
				LITERAL_DYNAMIC,
				...NO_OPEN_LIVE
			]
		}
	},
	{
		files: ['src/routes/accuracy-test/**'],
		rules: {
			'no-restricted-imports': ['error', { patterns: [NO_SUPABASE, NO_LIVE_IMPORT, signcheckOnly(['index.ts'])] }],
			'no-restricted-syntax': [
				'error',
				{ selector: 'ImportExpression[source.value=/^@supabase\\//]', message: NO_SUPABASE.message },
				{ selector: 'ImportExpression[source.value=/^#lib\\/signcheck\\//]', message: LIVE_MESSAGE },
				LITERAL_DYNAMIC,
				...NO_OPEN_LIVE
			]
		}
	},
	// Nothing in signcheck or the session feature logs: a hand point or a live state never reaches the console (F-492).
	// no-restricted-globals (below) also catches console reached another way (globalThis.console, const c = console).
	{
		files: ['src/lib/signcheck/**', 'src/lib/features/session/**'],
		rules: { 'no-console': 'error' }
	},
	{
		files: ['src/**'],
		ignores: ['src/lib/remote/**', 'src/service-worker/**'],
		rules: {
			'no-restricted-globals': ['error', { globals: NETWORK, checkGlobalObject: true }],
			'no-restricted-properties': ['error', { property: 'sendBeacon', message: NETWORK_MESSAGE }, ...CAMERA_PROPERTIES]
		}
	},
	{
		files: ['src/lib/remote/**', 'src/service-worker/**'],
		rules: { 'no-restricted-properties': ['error', ...CAMERA_PROPERTIES] }
	},
	// signcheck: no network, worker, capture or non-relative dynamic import; only load.ts may fetch our own model files and open the tracker worker (S3-07b).
	{
		files: ['src/lib/signcheck/**'],
		ignores: ['src/lib/signcheck/load.ts'],
		linterOptions: { noInlineConfig: true },
		rules: {
			'no-restricted-globals': [
				'error',
				{ globals: [...NETWORK, ...SIGNCHECK_BANNED, NO_CONSOLE], checkGlobalObject: true, globalObjects: SIGNCHECK_GLOBAL_OBJECTS }
			],
			'no-restricted-properties': ['error', ...SIGNCHECK_PROPERTIES],
			'no-restricted-syntax': ['error', ...SIGNCHECK_SYNTAX]
		}
	},
	{
		files: ['src/lib/signcheck/load.ts'],
		linterOptions: { noInlineConfig: true },
		rules: {
			'no-restricted-globals': [
				'error',
				{
					globals: [
						...NETWORK.filter((g) => g.name !== 'fetch'),
						...SIGNCHECK_BANNED.filter((g) => g.name !== 'Worker'),
						NO_CONSOLE
					],
					checkGlobalObject: true,
					globalObjects: SIGNCHECK_GLOBAL_OBJECTS
				}
			],
			'no-restricted-properties': ['error', ...SIGNCHECK_PROPERTIES],
			'no-restricted-syntax': ['error', ...SIGNCHECK_SYNTAX]
		}
	},
	// The skeleton's canvas is never read back, so no hand drawing can be saved or sent (LH-5, FR-42).
	{
		files: ['src/lib/signcheck/HandSkeleton.svelte'],
		linterOptions: { noInlineConfig: true },
		rules: {
			'no-restricted-properties': [
				'error',
				...SIGNCHECK_PROPERTIES,
				...['toDataURL', 'toBlob', 'getImageData', 'captureStream', 'transferToImageBitmap'].map((property) => ({
					property,
					message: 'The skeleton canvas is never read back, saved or sent (FR-42).'
				}))
			]
		}
	},
	// camera.ts is the one file that may open the camera (S3-15d).
	{
		files: ['src/lib/signcheck/camera.ts'],
		linterOptions: { noInlineConfig: true },
		rules: { 'no-restricted-properties': ['error', ...SIGNCHECK_PROPERTIES.filter((p) => p.property !== 'getUserMedia')] }
	},
	// core never reads the clock or makes a random number: both are handed in (code-structure.md § 3).
	{
		files: ['src/lib/core/**'],
		rules: {
			'no-restricted-globals': [
				'error',
				{
					globals: [...NETWORK, ...['Date', 'crypto', 'performance'].map((name) => ({ name, message: `${name}: ${HANDED_IN}` }))],
					checkGlobalObject: true
				}
			],
			'no-restricted-properties': [
				'error',
				{ property: 'sendBeacon', message: NETWORK_MESSAGE },
				{ object: 'Math', property: 'random', message: `Math.random: ${HANDED_IN}` },
				...CAMERA_PROPERTIES
			]
		}
	},
	{
		files: ['src/lib/features/**', 'src/routes/**'],
		rules: {
			'no-restricted-globals': ['error', { globals: [...NETWORK, ...SOUND], checkGlobalObject: true }],
			'svelte/no-restricted-html-elements': noRawElements(UI_ELEMENTS)
		}
	},
	{
		files: ['src/lib/features/session/**'],
		rules: { 'no-restricted-globals': ['error', { globals: [...NETWORK, ...SOUND, NO_CONSOLE], checkGlobalObject: true }] }
	},
	// The gallery (UB-05) is a tool, not the app, and is not in the release build: its own links may be plain <a>.
	// Everything else stays walled there.
	{
		files: ['src/routes/gallery/**'],
		rules: { 'svelte/no-restricted-html-elements': noRawElements(UI_ELEMENTS.filter((e) => e !== 'a')) }
	}
);
