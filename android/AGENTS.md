# android/: the Kotlin app

Local rules only. The root `AGENTS.md` is the rulebook. Not a Gradle project yet: that is Phase A1, which adds the commands here.

- Six Gradle modules: `app` (the features inside), `core` (plain Kotlin, no Android), `data`, `remote`, `signcheck`, `ui`.
- Libraries are declared `implementation`, not `api`. Parts are wired by hand; no Hilt.
- Source folders leave out the common package start, so `features/home` sits straight under `src/main/kotlin/`.
- The parts, what each may use, and the features are in the vault `_project/architecture/code-structure.md` § 3. A feature never uses another feature; it opens one through the app's navigation, handing over IDs only.
- **Reuse the `ui` module, never rebuild it.** Before making a button, dialog, dropdown, field, toast, loading, empty or error state or any other visual piece, use the one in `:ui`. If `:ui` lacks it, add it there with its gallery entry; never put a copy inside a feature. Rule: code-structure.md § 3.
- `core` is plain code: no screen, storage, network or camera. It never reads the clock or makes a random number; both are handed in.
- `signcheck` has no network code and never names another sign (FR-41, FR-42). Only `remote` talks to Supabase, and a guest never reaches it (NFR-20).
