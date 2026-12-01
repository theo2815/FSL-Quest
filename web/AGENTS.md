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
| `npm run test:e2e` | Browser tests (Playwright), `tests/*.spec.ts`. It builds and previews the site itself. Every test fails if any request goes to another host. Pictures go to `../review/<task>/web/` (git-ignored). |
| `npm run lint` | ESLint, which also holds the walls (below). |
| `python -X utf8 tools/verify.py web` (from the repo root) | Every website check: deps, walls, rawtext, build, types, unit, offline open, other hosts. Ends `RESULT PASS` or `RESULT FAIL`. |
| `python -X utf8 tools/selftest/web.py` (from the repo root) | Proves the walls: each planted mistake must be stopped, and the allowed code must pass. Run it after changing a wall. |

- **Imports:** `#lib/...` is `src/lib/` and `#shared/...` is the repo's `shared/` folder, read in place, never copied. Write the file extension (`#lib/data/text.svelte.ts`). `#shared/*` is in `package.json` `imports` for Vite and repeated in `tsconfig.json` `paths`, because TypeScript refuses an `imports` target outside `web/`.
- **Config:** SvelteKit 3 has no `svelte.config.js`; its options are in `vite.config.ts`.
- **Words:** `t(key, slots)` from `#lib/data/text.svelte.ts`; the language is `setLang()`. Until Settings stores it (S2), `?lang=fil` or `?lang=ceb` on any address picks it.
- **Offline:** `src/service-worker/index.ts` keeps the built files and the prerendered pages.
- **The walls** (UB-04). In `eslint.config.js`, with ESLint's own rules: each part of `src/lib` imports only what code-structure.md § 3 allows; another folder is imported as `#lib/<part>/...`, never with `..` or a root path, and our own code never with `import()`; `fetch`, `XMLHttpRequest`, `WebSocket`, `EventSource` and `sendBeacon` only in `src/lib/remote/` and the service worker; in `features/` and `routes/` no raw `button`, `a`, `dialog`, `select`, `input`, `textarea`, `table`, `progress`, `details`, no `audio` and no `Audio`. `tools/rawtext.py`: in `features/` and `routes/` no colour value and no `--p-` palette token, and no words typed in `.svelte` markup (gallery and sample files are left out of the words only). `tools/deps.py`: every library in `package.json` is in `tools/deps-allowed.json`.
