# web/: the SvelteKit website

Local rules only. The root `AGENTS.md` is the rulebook. Not a SvelteKit project yet: that is Phase A1, which adds the commands here.

- Static files only, no server at request time: every page must open offline.
- `src/routes/` holds one thin file per address; it only shows a feature's screen.
- The parts, what each may use, and the features are in the vault `_project/architecture/code-structure.md` § 3. A feature never uses another feature; it opens one through the app's navigation, handing over IDs only.
- **Reuse `src/lib/ui/`, never rebuild it.** Before making a button, dialog, dropdown, field, toast, loading, empty or error state or any other visual piece, use the one in `ui`. If `ui` lacks it, add it there with its gallery entry; never put a copy inside a feature. Rule: code-structure.md § 3.
- `core` is plain code: no screen, storage, network or camera. It never reads the clock or makes a random number; both are handed in.
- `signcheck` has no network code and never names another sign (FR-41, FR-42). Only `remote` talks to Supabase, and a guest never reaches it (NFR-20).

## Commands
Run in `web/` unless said otherwise. Node 22.17 or newer; npm.

| Command | What it does |
|---|---|
| `npm install` | Installs the packages from the lock file. Playwright uses the Chrome on the laptop (`channel: 'chrome'`); never run `playwright install`. |
| `npm run dev` | The site on a local server while you work. |
| `npm run build` | The static site into `build/` (adapter-static; every page prerendered). |
| `npm run preview` | Serves `build/` at http://localhost:4173. |
| `npm run check` | Types: svelte-check, then the service worker's own TypeScript project. A text key that does not exist fails here. |
| `npm test` | Unit tests (Vitest), `src/**/*.test.ts`. The text loader is tested against `shared/rules/text-examples.json`. |
| `npm run test:e2e` | Browser tests (Playwright), `tests/*.spec.ts`. It builds and serves both sites itself, one after the other: the gallery build at :4174, then the release site at :4173. Every test fails if any request goes to another host. The report for `verify.py` is `test-results/results.json`. |
| `npm run gallery` | The gallery on a local server: open the address it prints with `/gallery` at the end. `-- --host` shows it on a phone on the same Wi-Fi. Add `?lang=fil` or `?lang=ceb`, and `&character=off` to hide every character. |
| `npm run build:gallery` | The gallery build into `build-gallery/` (`vite build --mode gallery`). `npm run preview:gallery` serves those files at :4174. |
| `REVIEW=UB-nn npx playwright test --project=gallery -g "<entries>"` | Saves the pictures of those gallery entries to `../review/UB-nn/web/` (git-ignored): 360 and 1366 px in English, 360 px in Filipino and Cebuano, and a grey one at 360 px. A long phone page gives several pictures per version, one screen each (`-360.png`, `-360-2.png`, ...; the grey one `-360-grey-2.png`, ...). `-g` takes the test titles, such as `ui/Button` or `screen/scr-09`. |
| `npm run lint` | ESLint, which also holds the walls (below). |
| `python -X utf8 tools/verify.py web` (from the repo root) | Every website check: deps, walls, rawtext, build, samples, states, types, unit, then one browser run read as offline open, other hosts, accessibility, overflow, targets, status, skip, no-character, sound, motion, languages, gallery self-test, bao (CH-11B: Bao's art offline, cues once, still when reduced, hidden; CH-11F, `tests/bao-lesson.spec.ts`: the lesson moments and the completion crossing; CH-11D, `tests/bao-screens.spec.ts`: the catalog pose, face and line on the screens outside the lesson), browser tests (every listed test ran and passed), report self-test. Ends `RESULT PASS` or `RESULT FAIL`. On CI the browser tests run on 4 machines (`--shard`), and `E2E_REPORT=<file>` makes it read their merged report instead of running Playwright (UB-11d). |
| `python -X utf8 tools/states.py web [SCR-nn ... \| --all]` (from the repo root) | How many drawn states have a sample. Fails on a sample of a state never drawn, two samples of one state, and, for the screens named, a state with no sample. A screen task runs it with its screen IDs. |
| `python -X utf8 tools/selftest/web.py` (from the repo root) | Proves the walls: each planted mistake must be stopped, and the allowed code must pass. Run it after changing a wall. |
| `python -X utf8 tools/selftest/gallery.py` (from the repo root) | Proves `states.py` and `no_samples.py`, with one real release build where a feature imports a sample. The browser checks prove themselves in every run on `tests/fixtures/` (Good passes every check, Bad fails each). |

- **Imports:** `#lib/...` is `src/lib/` and `#shared/...` is the repo's `shared/` folder, read in place, never copied. Write the file extension (`#lib/data/text.svelte.ts`). `#shared/*` is in `package.json` `imports` for Vite and repeated in `tsconfig.json` `paths`, because TypeScript refuses an `imports` target outside `web/`.
- **Config:** SvelteKit 3 has no `svelte.config.js`; its options are in `vite.config.ts`.
- **Words:** `t(key, slots)` from `#lib/data/text.svelte.ts`; the language is `setLang()`. Until Settings stores it (S2), `?lang=fil` or `?lang=ceb` on any address picks it.
- **Offline:** `src/service-worker/index.ts` keeps the built files and the prerendered pages.
- **The walls** (UB-04). In `eslint.config.js`, with ESLint's own rules: each part of `src/lib` imports only what code-structure.md § 3 allows; another folder is imported as `#lib/<part>/...`, never with `..` or a root path, and our own code never with `import()`; `fetch`, `XMLHttpRequest`, `WebSocket`, `EventSource` and `sendBeacon` only in `src/lib/remote/` and the service worker; in `features/` and `routes/` no raw `button`, `a`, `dialog`, `select`, `input`, `textarea`, `table`, `progress`, `details`, no `audio` and no `Audio`. `tools/rawtext.py`: in `features/` and `routes/` no colour value and no `--p-` palette token, and no words typed in `.svelte` markup (gallery and sample files are left out of the words only). `tools/deps.py`: every library in `package.json` is in `tools/deps-allowed.json`. The gallery's own pages (`src/routes/gallery/`) may use a plain `<a>`; every other element stays walled there.
- **The gallery** (UB-05) finds its entries by file name, so a task only adds files:
  - a `ui` piece: `src/lib/ui/<Piece>.gallery.svelte`, every state of the piece, at `/gallery/ui/<Piece>`. `ui` cannot import the text loader, so the gallery hands the entry its words: `let { t }: { t: (key: string) => string } = $props();`, then real lines such as `t('btn.start')`. Show the states as `<div class="states"><div class="cell">…<small>state name</small></div></div>` (styled by the gallery). A frame or layout (`AppFrame` and what goes in it) takes its layout from its own width, so show it full width in a box: `<div class="frames"><div class="cell"><div class="shot">…</div><small>state name</small></div></div>`;
  - a screen: `<Name>.samples.ts` beside `<Name>.svelte` in its feature folder, exporting `samples = { marker: 'FSLQ-SAMPLE', list: [{ mockup: 'scr-09a', state: {...}, leads: { onStart: 'scr-11', onBack: null } }] }`, one item per drawn state, at `/gallery/screen/<mockup>`. The gallery shows the screen with `state` and one callback per key of `leads`: it opens the named state (the tap-through), or does nothing for `null`. So `leads` names every event of the screen. The marker lets `tools/no_samples.py` prove the release build holds no sample; never import a sample file from the app. A screen that also uses the `$state` rune renames the prop (`let { state: screen } = $props()`): beside `$state`, Svelte reads `$state` as a store of `state` (UB-22). A sheet screen (SCR-07) is only its open `Sheet`: the gallery shows it over an empty page.
  - The marks the checks read are `data-instruction`, `data-status` (an icon and words), `data-camera-step` (holds a working `data-skip` that says "Skip for now"), `data-skip` and `data-mascot`, set inside the `ui` pieces. Only `[data-entry]` (the entry, not the gallery's own links) is checked for targets, status, skip, overflow and the character; axe checks the whole page.
  - The gallery is only in the gallery build: `import.meta.env.MODE` drops it from `npm run build`, and `vite.config.ts` lets its route go unseen there.
